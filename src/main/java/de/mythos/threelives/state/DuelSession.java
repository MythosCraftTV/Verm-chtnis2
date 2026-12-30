package de.mythos.threelives.state;

import java.util.UUID;

public class DuelSession {
    public final UUID playerA;
    public final UUID playerB;
    public final long startedAtEpochMs;

    public DuelSession(UUID playerA, UUID playerB) {
        this.playerA = playerA;
        this.playerB = playerB;
        this.startedAtEpochMs = System.currentTimeMillis();
    }

    public boolean involves(UUID uuid) {
        return playerA.equals(uuid) || playerB.equals(uuid);
    }

    public UUID opponentOf(UUID uuid) {
        return playerA.equals(uuid) ? playerB : playerA;
    }
}
