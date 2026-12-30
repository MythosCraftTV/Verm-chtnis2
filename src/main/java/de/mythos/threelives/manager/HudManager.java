package de.mythos.threelives.manager;

import de.mythos.threelives.ThreeLivesMod;
import de.mythos.threelives.state.DownedState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.UUID;

public class HudManager {

    public void sendHud(MinecraftServer server, ServerPlayerEntity player, ThreeLivesMod mod) {
        UUID uuid = player.getUuid();
        int lives = mod.getStorage().getLives(uuid, mod.getConfig().startingLives);

        String hearts = formatHearts(lives, mod.getConfig().startingLives);
        StringBuilder line = new StringBuilder(hearts);

        if (mod.getBountyManager().hasExtraHeartDisplay(uuid)) {
            line.append("  ❤");
        }

        UUID bountyTargetUuid = mod.getBountyManager().getTarget(uuid);
        if (bountyTargetUuid != null) {
            var entry = server.getPlayerManager().getPlayerList().stream()
                    .filter(p -> p.getUuid().equals(bountyTargetUuid))
                    .findFirst();
            String targetName = entry.map(p -> p.getGameProfile().getName()).orElse(bountyTargetUuid.toString().substring(0, 8));
            line.append("  [Kopfgeld: ").append(targetName).append("]");
        }

        if (mod.getCombatManager().isInCombat(uuid)) {
            int sec = mod.getCombatManager().getRemainingSeconds(uuid);
            line.append("  <Im Kampf - ").append(sec).append(" sec>");
        }

        if (mod.getDownedManager().isDowned(uuid)) {
            DownedState state = mod.getDownedManager().get(uuid);
            line.append("  [AM BODEN - ").append(state.remainingSeconds()).append("s | /bleedout]");
        }

        player.sendMessage(Text.literal(line.toString()), true);
    }

    private String formatHearts(int lives, int maxLives) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < maxLives; i++) {
            sb.append(i < lives ? "🩵" : "🖤");
            if (i < maxLives - 1) sb.append(" ");
        }
        return sb.toString();
    }
}
