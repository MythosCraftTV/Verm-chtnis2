package de.mythos.threelives.manager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BountyManager {
    private final Map<UUID, UUID> viewerToTarget = new HashMap<>();
    private final Map<UUID, Long> extraHeartUntil = new HashMap<>();

    public void setBounty(UUID viewer, UUID target) {
        viewerToTarget.put(viewer, target);
    }

    public void clearBounty(UUID viewer) {
        viewerToTarget.remove(viewer);
    }

    public void clearAll() {
        viewerToTarget.clear();
        extraHeartUntil.clear();
    }

    public UUID getTarget(UUID viewer) {
        return viewerToTarget.get(viewer);
    }

    public void grantExtraHeartDisplay(UUID hunter, int seconds) {
        extraHeartUntil.put(hunter, System.currentTimeMillis() + seconds * 1000L);
    }

    public boolean hasExtraHeartDisplay(UUID hunter) {
        Long until = extraHeartUntil.get(hunter);
        if (until == null) return false;
        if (System.currentTimeMillis() >= until) {
            extraHeartUntil.remove(hunter);
            return false;
        }
        return true;
    }
}
