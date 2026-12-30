package de.mythos.threelives.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import de.mythos.threelives.ThreeLivesMod;
import de.mythos.threelives.state.DownedState;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.GameProfileArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.UUID;

public class ModCommands {

    public static void register(ThreeLivesMod mod) {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {

            dispatcher.register(CommandManager.literal("kopfgeld")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.literal("set")
                            .then(CommandManager.argument("viewer", GameProfileArgumentType.gameProfile())
                                    .then(CommandManager.argument("target", GameProfileArgumentType.gameProfile())
                                            .executes(ctx -> {
                                                var viewer = GameProfileArgumentType.getProfile(ctx, "viewer").iterator().next();
                                                var target = GameProfileArgumentType.getProfile(ctx, "target").iterator().next();
                                                mod.getBountyManager().setBounty(viewer.getId(), target.getId());
                                                ctx.getSource().sendFeedback(() -> Text.literal("Kopfgeld gesetzt: " + viewer.getName() + " -> " + target.getName()), true);
                                                return 1;
                                            }))))
                    .then(CommandManager.literal("clear")
                            .then(CommandManager.argument("viewer", GameProfileArgumentType.gameProfile())
                                    .executes(ctx -> {
                                        var viewer = GameProfileArgumentType.getProfile(ctx, "viewer").iterator().next();
                                        mod.getBountyManager().clearBounty(viewer.getId());
                                        ctx.getSource().sendFeedback(() -> Text.literal("Kopfgeld entfernt für " + viewer.getName()), true);
                                        return 1;
                                    })))
                    .then(CommandManager.literal("resetall")
                            .executes(ctx -> {
                                mod.getBountyManager().clearAll();
                                ctx.getSource().sendFeedback(() -> Text.literal("Alle Kopfgelder zurückgesetzt."), true);
                                return 1;
                            })));

            dispatcher.register(CommandManager.literal("duell")
                    .then(CommandManager.argument("target", GameProfileArgumentType.gameProfile())
                            .executes(ctx -> {
                                ServerPlayerEntity sender = ctx.getSource().getPlayerOrThrow();
                                var targetProfile = GameProfileArgumentType.getProfile(ctx, "target").iterator().next();
                                UUID senderId = sender.getUuid();
                                UUID targetId = targetProfile.getId();

                                if (senderId.equals(targetId)) {
                                    sender.sendMessage(Text.literal("Du kannst dich nicht selbst herausfordern."));
                                    return 0;
                                }
                                if (mod.getDuelManager().isInDuel(senderId) || mod.getDuelManager().isInDuel(targetId)) {
                                    sender.sendMessage(Text.literal("Einer von euch befindet sich bereits in einem Duell."));
                                    return 0;
                                }
                                if (mod.getDuelManager().isOnCooldown(senderId, mod.getConfig().duelCooldownSeconds)) {
                                    sender.sendMessage(Text.literal("Duell-Cooldown aktiv."));
                                    return 0;
                                }
                                int max = mod.getConfig().maxDuelChallengesPerPlayer;
                                if (mod.getDuelManager().getChallengesUsed(senderId) >= max) {
                                    sender.sendMessage(Text.literal("Du hast dein Duell-Limit (" + max + ") im Projekt erreicht."));
                                    return 0;
                                }

                                mod.getDuelManager().incrementChallengesUsed(senderId);
                                mod.getDuelManager().createRequest(senderId, targetId, mod.getConfig().duelRequestTimeoutSeconds);

                                sender.sendMessage(Text.literal("Duell-Anfrage an " + targetProfile.getName() + " gesendet."));
                                ServerPlayerEntity targetPlayer = ctx.getSource().getServer().getPlayerManager().getPlayer(targetId);
                                if (targetPlayer != null) {
                                    targetPlayer.sendMessage(Text.literal(sender.getName().getString() + " fordert dich zum Duell heraus! Nutze /duell accept oder /duell decline."));
                                }
                                return 1;
                            }))
                    .then(CommandManager.literal("accept")
                            .executes(ctx -> {
                                ServerPlayerEntity target = ctx.getSource().getPlayerOrThrow();
                                UUID challengerId = mod.getDuelManager().getPendingChallenger(target.getUuid());
                                if (challengerId == null) {
                                    target.sendMessage(Text.literal("Keine offene Duell-Anfrage vorhanden."));
                                    return 0;
                                }
                                mod.getDuelManager().clearRequest(target.getUuid());
                                mod.getDuelManager().startDuel(challengerId, target.getUuid());
                                target.sendMessage(Text.literal("Duell gestartet! Während des Duells gehen keine Herzen verloren."));
                                ServerPlayerEntity challenger = ctx.getSource().getServer().getPlayerManager().getPlayer(challengerId);
                                if (challenger != null) {
                                    challenger.sendMessage(Text.literal("Duell gestartet! Während des Duells gehen keine Herzen verloren."));
                                }
                                return 1;
                            }))
                    .then(CommandManager.literal("decline")
                            .executes(ctx -> {
                                ServerPlayerEntity target = ctx.getSource().getPlayerOrThrow();
                                UUID challengerId = mod.getDuelManager().getPendingChallenger(target.getUuid());
                                if (challengerId == null) {
                                    target.sendMessage(Text.literal("Keine offene Duell-Anfrage vorhanden."));
                                    return 0;
                                }
                                mod.getDuelManager().clearRequest(target.getUuid());
                                target.sendMessage(Text.literal("Duell abgelehnt."));
                                ServerPlayerEntity challenger = ctx.getSource().getServer().getPlayerManager().getPlayer(challengerId);
                                if (challenger != null) {
                                    challenger.sendMessage(Text.literal(target.getName().getString() + " hat das Duell abgelehnt."));
                                }
                                return 1;
                            }))
                    .then(CommandManager.literal("status")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                int used = mod.getDuelManager().getChallengesUsed(player.getUuid());
                                int max = mod.getConfig().maxDuelChallengesPerPlayer;
                                boolean active = mod.getDuelManager().isInDuel(player.getUuid());
                                player.sendMessage(Text.literal("Duelle: " + used + "/" + max + " genutzt | Aktiv: " + (active ? "Ja" : "Nein")));
                                return 1;
                            })));

            dispatcher.register(CommandManager.literal("heart")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.argument("target", GameProfileArgumentType.gameProfile())
                            .then(CommandManager.argument("amount", IntegerArgumentType.integer(0, 20))
                                    .executes(ctx -> {
                                        var profile = GameProfileArgumentType.getProfile(ctx, "target").iterator().next();
                                        int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                        mod.setLivesAndCheckBan(ctx.getSource().getServer(), profile.getId(), profile.getName(), amount);
                                        ctx.getSource().sendFeedback(() -> Text.literal("Leben von " + profile.getName() + " auf " + amount + " gesetzt."), true);
                                        return 1;
                                    }))));

            dispatcher.register(CommandManager.literal("bleedout")
                    .executes(ctx -> {
                        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                        DownedState state = mod.getDownedManager().get(player.getUuid());
                        if (state == null) {
                            player.sendMessage(Text.literal("Du liegst gerade nicht am Boden."));
                            return 0;
                        }
                        mod.resolveBleedoutDeath(ctx.getSource().getServer(), player, state);
                        return 1;
                    }));

            dispatcher.register(CommandManager.literal("threelives")
                    .then(CommandManager.literal("reload")
                            .requires(src -> src.hasPermissionLevel(2))
                            .executes(ctx -> {
                                mod.reloadConfig();
                                ctx.getSource().sendFeedback(() -> Text.literal("Three Lives Config neu geladen."), true);
                                return 1;
                            }))
                    .then(CommandManager.literal("combat")
                            .executes(ctx -> {
                                ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                if (mod.getCombatManager().isInCombat(player.getUuid())) {
                                    player.sendMessage(Text.literal("Im Kampf: " + mod.getCombatManager().getRemainingSeconds(player.getUuid()) + "s verbleibend."));
                                } else {
                                    player.sendMessage(Text.literal("Du bist aktuell nicht im Kampf."));
                                }
                                return 1;
                            }))
                    .then(CommandManager.literal("status")
                            .then(CommandManager.argument("target", GameProfileArgumentType.gameProfile())
                                    .executes(ctx -> {
                                        var profile = GameProfileArgumentType.getProfile(ctx, "target").iterator().next();
                                        int lives = mod.getStorage().getLives(profile.getId(), mod.getConfig().startingLives);
                                        ctx.getSource().sendFeedback(() -> Text.literal(profile.getName() + " hat " + lives + " Leben."), false);
                                        return 1;
                                    })))
                    .then(CommandManager.literal("reset")
                            .requires(src -> src.hasPermissionLevel(2))
                            .then(CommandManager.argument("target", GameProfileArgumentType.gameProfile())
                                    .executes(ctx -> {
                                        var profile = GameProfileArgumentType.getProfile(ctx, "target").iterator().next();
                                        mod.getStorage().setLives(profile.getId(), mod.getConfig().startingLives);
                                        ctx.getSource().sendFeedback(() -> Text.literal("Leben von " + profile.getName() + " auf " + mod.getConfig().startingLives + " zurückgesetzt."), true);
                                        return 1;
                                    }))));
        });
    }
}
