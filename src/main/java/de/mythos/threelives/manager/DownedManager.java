package de.mythos.threelives.manager;

import de.mythos.threelives.state.DownedState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DownedManager {
    private final Map<UUID, DownedState> downedPlayers = new HashMap<>();

    public void setDowned(UUID player, boolean inCombat, UUID lastAttacker, int bleedoutSeconds) {
        long expiry = System.currentTimeMillis() + bleedoutSeconds * 1000L;
        downedPlayers.put(player, new DownedState(player, inCombat, lastAttacker, expiry));
    }

    public boolean isDowned(UUID player) {
        return downedPlayers.containsKey(player);
    }

    public DownedState get(UUID player) {
        return downedPlayers.get(player);
    }

    public Map<UUID, DownedState> all() {
        return downedPlayers;
    }

    public void remove(UUID player) {
        downedPlayers.remove(player);
    }
}
