package org.bytechen.rottenruins.core.anomaly;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToIntFunction;

public final class AnomalyState<K extends Enum<K>> {
    private final ToIntFunction<K> maximum;
    private final Map<K, Integer> progress;
    private final Map<HitKey<K>, Long> nextHits = new HashMap<>();

    public AnomalyState(Class<K> type, ToIntFunction<K> maximum) {
        this.maximum = maximum;
        progress = new EnumMap<>(type);
    }

    public int get(K type) { return progress.getOrDefault(type, 0); }
    public boolean hasAny() { return !progress.isEmpty(); }

    public void set(K type, int value) {
        int clamped = Math.max(0, Math.min(maximum.applyAsInt(type), value));
        if (clamped == 0) {
            progress.remove(type);
        } else {
            progress.put(type, clamped);
        }
    }

    public boolean add(K type, int amount) {
        if (amount <= 0) return false;
        set(type, (int) Math.min(maximum.applyAsInt(type), (long) get(type) + amount));
        return get(type) >= maximum.applyAsInt(type);
    }

    public boolean canHit(K type, UUID attacker, long now) {
        return now >= nextHits.getOrDefault(new HitKey<>(type, attacker), Long.MIN_VALUE);
    }

    public void recordHit(K type, UUID attacker, long now, int interval) {
        nextHits.put(new HitKey<>(type, attacker), now + Math.max(1, interval));
    }

    public void tick(long now) {
        nextHits.values().removeIf(next -> next <= now);
    }

    public void clear() {
        progress.clear();
        nextHits.clear();
    }

    private record HitKey<K>(K type, UUID attacker) {}
}
