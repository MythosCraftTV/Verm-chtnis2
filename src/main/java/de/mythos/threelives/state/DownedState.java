package de.mythos.threelives.state;

import java.util.UUID;

public class DownedState {
    public final UUID playerUuid;
    public final boolean inCombat;
    public final UUID lastAttacker;
    public final long expiresAtEpochMs;
    public UUID revivingBy;
    public int reviveTicksProgress;

    public DownedState(UUID playerUuid, boolean inCombat, UUID lastAttacker, long expiresAtEpochMs) {
        this.playerUuid = playerUuid;
        this.inCombat = inCombat;
        this.lastAttacker = lastAttacker;
        this.expiresAtEpochMs = expiresAtEpochMs;
    }

    public long remainingSeconds() {
        return Math.max(0L, (expiresAtEpochMs - System.currentTimeMillis() + 999L) / 1000L);
    }
}
