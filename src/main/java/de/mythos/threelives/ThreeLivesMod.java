package de.mythos.threelives;

import de.mythos.threelives.command.ModCommands;
import de.mythos.threelives.config.ModConfig;
import de.mythos.threelives.config.PlayerLivesStorage;
import de.mythos.threelives.manager.*;
import de.mythos.threelives.state.DownedState;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.BannedPlayerEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;

import java.util.*;

public class ThreeLivesMod implements DedicatedServerModInitializer {
    public static final String MOD_ID = "three_lives";

    private ModConfig config;
    private PlayerLivesStorage storage;
    private CombatManager combatManager;
    private DownedManager downedManager;
    private BountyManager bountyManager;
    private DuelManager duelManager;
    private HudManager hudManager;

    private int tickCounter = 0;

    @Override
    public void onInitializeServer() {
        this.config = ModConfig.load();
        this.storage = new PlayerLivesStorage();
        this.storage.load();

        this.combatManager = new CombatManager();
        this.downedManager = new DownedManager();
        this.bountyManager = new BountyManager();
        this.duelManager = new DuelManager();
        this.hudManager = new HudManager();

        ModCommands.register(this);
        registerEvents();
    }

    private void registerEvents() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            if (!storage.hasPlayer(player.getUuid())) {
                storage.setLives(player.getUuid(), config.startingLives);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayerEntity player = handler.player;
            UUID uuid = player.getUuid();

            if (combatManager.isInCombat(uuid) && !duelManager.isInDuel(uuid) && config.combatLogKillsPlayer) {
                combatManager.clearCombat(uuid);
                downedManager.remove(uuid);
                int current = storage.getLives(uuid, config.startingLives);
                int next = Math.max(0, current - 1);
                setLivesAndCheckBan(server, uuid, player.getGameProfile().getName(), next);
                server.getPlayerManager().broadcast(Text.literal(player.getGameProfile().getName() + " hat sich im Kampf ausgeloggt und 1 Leben verloren!"), false);
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity victim)) {
                return true;
            }

            UUID victimId = victim.getUuid();

            if (victim.getY() <= config.voidThresholdY) {
                boolean wasInCombat = combatManager.isInCombat(victimId) && !duelManager.isInDuel(victimId);
                downedManager.remove(victimId);
                combatManager.clearCombat(victimId);
                duelManager.endDuelFor(victimId);
                if (wasInCombat) {
                    int next = Math.max(0, storage.getLives(victimId, config.startingLives) - 1);
                    setLivesAndCheckBan(victim.getServer(), victimId, victim.getGameProfile().getName(), next);
                }
                return true;
            }

            if (downedManager.isDowned(victimId)) {
                return false;
            }

            Entity attackerEntity = source.getAttacker();
            if (attackerEntity instanceof ServerPlayerEntity attacker && !attacker.getUuid().equals(victimId)) {
                if (!duelManager.areInSameDuel(attacker.getUuid(), victimId)) {
                    combatManager.tagCombat(attacker.getUuid(), victimId, config.combatTagSeconds);
                    combatManager.tagCombat(victimId, attacker.getUuid(), config.combatTagSeconds);
                }
            }

            if (victim.getHealth() - amount <= 0.0f) {
                if (duelManager.isInDuel(victimId)) {
                    duelManager.endDuelFor(victimId);
                    victim.setHealth(victim.getMaxHealth());
                    victim.getServer().getPlayerManager().broadcast(Text.literal("Das Duell ist beendet! Es gingen keine Herzen verloren."), false);
                    return false;
                }

                handleEnterDowned(victim, source);
                return false;
            }

            return true;
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient() || !(player instanceof ServerPlayerEntity rescuer)) {
                return ActionResult.PASS;
            }
            if (!(entity instanceof ServerPlayerEntity downedPlayer)) {
                return ActionResult.PASS;
            }
            if (!rescuer.isSneaking()) {
                return ActionResult.PASS;
            }

            DownedState state = downedManager.get(downedPlayer.getUuid());
            if (state == null) {
                return ActionResult.PASS;
            }

            state.revivingBy = rescuer.getUuid();
            state.reviveTicksProgress += 2;
            int requiredTicks = config.reviveDurationSeconds * 20;

            rescuer.sendMessage(Text.literal("Belebe " + downedPlayer.getGameProfile().getName() + " wieder... " + (state.reviveTicksProgress * 100 / requiredTicks) + "%"), true);

            if (state.reviveTicksProgress >= requiredTicks) {
                downedManager.remove(downedPlayer.getUuid());
                downedPlayer.setHealth(Math.max(1.0f, config.reviveHealthHalfHearts));
                downedPlayer.sendMessage(Text.literal("Du wurdest von " + rescuer.getGameProfile().getName() + " wiederbelebt!"), false);
                rescuer.sendMessage(Text.literal("Du hast " + downedPlayer.getGameProfile().getName() + " wiederbelebt!"), false);
            }
            return ActionResult.SUCCESS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;
            if (tickCounter % 20 != 0) {
                return;
            }

            List<UUID> expired = new ArrayList<>();
            for (Map.Entry<UUID, DownedState> entry : downedManager.all().entrySet()) {
                DownedState state = entry.getValue();
                if (System.currentTimeMillis() >= state.expiresAtEpochMs) {
                    expired.add(entry.getKey());
                } else {
                    state.reviveTicksProgress = Math.max(0, state.reviveTicksProgress - 1);
                }
            }

            for (UUID uuid : expired) {
                DownedState state = downedManager.get(uuid);
                ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
                if (state != null) {
                    if (player != null) {
                        resolveBleedoutDeath(server, player, state);
                    } else {
                        downedManager.remove(uuid);
                    }
                }
            }

            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                hudManager.sendHud(server, player, this);
            }
        });
    }

    private void handleEnterDowned(ServerPlayerEntity victim, DamageSource source) {
        UUID victimId = victim.getUuid();
        Entity attackerEntity = source.getAttacker();
        UUID attackerId = attackerEntity instanceof ServerPlayerEntity p ? p.getUuid() : combatManager.getLastOpponent(victimId);

        boolean inCombat = combatManager.isInCombat(victimId) || attackerId != null;
        victim.setHealth(1.0f);
        downedManager.setDowned(victimId, inCombat, attackerId, config.downedBleedoutSeconds);
        victim.sendMessage(Text.literal("Du liegst am Boden! Ein Spieler kann dich mit Shift + Rechtsklick wiederbeleben oder nutze /bleedout."), false);
    }

    public void resolveBleedoutDeath(MinecraftServer server, ServerPlayerEntity victim, DownedState state) {
        UUID victimId = victim.getUuid();
        downedManager.remove(victimId);
        combatManager.clearCombat(victimId);

        UUID bountyTarget = bountyManager.getTarget(victimId);
        if (state.lastAttacker != null && state.lastAttacker.equals(bountyTarget)) {
            bountyManager.clearBounty(victimId);
            victim.sendMessage(Text.literal("Du wurdest von deinem Kopfgeld-Ziel besiegt. Kein Herzverlust."), false);
            return;
        }

        if (state.inCombat) {
            int next = Math.max(0, storage.getLives(victimId, config.startingLives) - 1);
            String attackerName = "einem Gegner";
            if (state.lastAttacker != null) {
                ServerPlayerEntity att = server.getPlayerManager().getPlayer(state.lastAttacker);
                if (att != null) {
                    attackerName = att.getGameProfile().getName();
                }
                UUID attBounty = bountyManager.getTarget(state.lastAttacker);
                if (victimId.equals(attBounty)) {
                    bountyManager.grantExtraHeartDisplay(state.lastAttacker, config.bountyExtraHeartDisplaySeconds);
                }
            }
            String msg = config.combatKillFormat
                    .replace("{victim}", victim.getGameProfile().getName())
                    .replace("{attacker}", attackerName);
            server.getPlayerManager().broadcast(Text.literal(msg), false);
            setLivesAndCheckBan(server, victimId, victim.getGameProfile().getName(), next);
        } else {
            victim.sendMessage(Text.literal("Du bist verblutet (außerhalb des Kampfes, kein Herzverlust)."), false);
        }
    }

    public void setLivesAndCheckBan(MinecraftServer server, UUID uuid, String playerName, int lives) {
        storage.setLives(uuid, lives);
        if (lives <= 0) {
            BannedPlayerEntry entry = new BannedPlayerEntry(
                    new com.mojang.authlib.GameProfile(uuid, playerName),
                    null,
                    "ThreeLivesMod",
                    null,
                    config.banReason
            );
            server.getPlayerManager().getUserBanList().add(entry);

            ServerPlayerEntity online = server.getPlayerManager().getPlayer(uuid);
            if (online != null) {
                online.networkHandler.disconnect(Text.literal(config.banReason));
            }
        }
    }

    public void reloadConfig() {
        this.config = ModConfig.load();
    }

    public ModConfig getConfig() { return config; }
    public PlayerLivesStorage getStorage() { return storage; }
    public CombatManager getCombatManager() { return combatManager; }
    public DownedManager getDownedManager() { return downedManager; }
    public BountyManager getBountyManager() { return bountyManager; }
    public DuelManager getDuelManager() { return duelManager; }
}
