package de.mythos.threelives.manager;

import de.mythos.threelives.state.DuelSession;

import java.util.*;

public class DuelManager {
    private final Map<UUID, Integer> challengesUsed = new HashMap<>();
    private final Map<UUID, UUID> pendingRequests = new HashMap<>();
    private final Map<UUID, Long> requestExpiry = new HashMap<>();
    private final Map<UUID, Long> lastDuelEnded = new HashMap<>();
    private final List<DuelSession> activeDuels = new ArrayList<>();

    public int getChallengesUsed(UUID player) {
        return challengesUsed.getOrDefault(player, 0);
    }

    public void incrementChallengesUsed(UUID player) {
        challengesUsed.put(player, getChallengesUsed(player) + 1);
    }

    public void createRequest(UUID challenger, UUID target, int timeoutSeconds) {
        pendingRequests.put(target, challenger);
        requestExpiry.put(target, System.currentTimeMillis() + timeoutSeconds * 1000L);
    }

    public UUID getPendingChallenger(UUID target) {
        Long exp = requestExpiry.get(target);
        if (exp == null || System.currentTimeMillis() > exp) {
            pendingRequests.remove(target);
            requestExpiry.remove(target);
            return null;
        }
        return pendingRequests.get(target);
    }

    public void clearRequest(UUID target) {
        pendingRequests.remove(target);
        requestExpiry.remove(target);
    }

    public boolean isOnCooldown(UUID player, int cooldownSeconds) {
        Long last = lastDuelEnded.get(player);
        return last != null && (System.currentTimeMillis() - last) < cooldownSeconds * 1000L;
    }

    public void startDuel(UUID a, UUID b) {
        activeDuels.add(new DuelSession(a, b));
    }

    public boolean isInDuel(UUID player) {
        return activeDuels.stream().anyMatch(d -> d.involves(player));
    }

    public boolean areInSameDuel(UUID a, UUID b) {
        return activeDuels.stream().anyMatch(d -> d.involves(a) && d.involves(b));
    }

    public void endDuelFor(UUID player) {
        activeDuels.removeIf(d -> {
            if (d.involves(player)) {
                lastDuelEnded.put(d.playerA, System.currentTimeMillis());
                lastDuelEnded.put(d.playerB, System.currentTimeMillis());
                return true;
            }
            return false;
        });
    }
}
