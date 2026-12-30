package de.mythos.threelives.manager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CombatManager {
    private final Map<UUID, Long> combatExpiry = new HashMap<>();
    private final Map<UUID, UUID> lastOpponent = new HashMap<>();

    public void tagCombat(UUID player, UUID opponent, int durationSeconds) {
        long expiry = System.currentTimeMillis() + durationSeconds * 1000L;
        combatExpiry.put(player, expiry);
        if (opponent != null) {
            lastOpponent.put(player, opponent);
        }
    }

    public boolean isInCombat(UUID player) {
        Long expiry = combatExpiry.get(player);
        if (expiry == null) return false;
        if (System.currentTimeMillis() >= expiry) {
            clearCombat(player);
            return false;
        }
        return true;
    }

    public int getRemainingSeconds(UUID player) {
        Long expiry = combatExpiry.get(player);
        if (expiry == null) return 0;
        long diff = expiry - System.currentTimeMillis();
        if (diff <= 0) {
            clearCombat(player);
            return 0;
        }
        return (int) ((diff + 999L) / 1000L);
    }

    public UUID getLastOpponent(UUID player) {
        return lastOpponent.get(player);
    }

    public void clearCombat(UUID player) {
        combatExpiry.remove(player);
        lastOpponent.remove(player);
    }
}
