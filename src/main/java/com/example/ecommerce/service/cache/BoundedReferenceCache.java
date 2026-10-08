package com.example.ecommerce.service.cache;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.function.Supplier;

/** Small, bounded cache for immutable reference data, never transactional stock or permissions. */
public final class BoundedReferenceCache<K, V> {
    private final LinkedHashMap<K, Entry<V>> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final Duration ttl;
    private final int maxEntries;
    private final Clock clock;
    private final boolean enabled;

    public BoundedReferenceCache(boolean enabled, Duration ttl, int maxEntries, Clock clock) {
        if (ttl.isNegative() || ttl.isZero() || maxEntries < 1) {
            throw new IllegalArgumentException("Reference cache requires positive TTL and capacity");
        }
        this.enabled = enabled;
        this.ttl = ttl;
        this.maxEntries = maxEntries;
        this.clock = clock;
    }

    public synchronized V get(K key, Supplier<V> loader) {
        if (!enabled) return loader.get();
        Entry<V> entry = entries.get(key);
        if (entry != null && clock.millis() < entry.expiresAt()) return entry.value();
        // The loader runs once for concurrent misses; failures are never cached.
        V value = java.util.Objects.requireNonNull(loader.get());
        entries.put(key, new Entry<>(value, clock.millis() + ttl.toMillis()));
        while (entries.size() > maxEntries) entries.remove(entries.keySet().iterator().next());
        return value;
    }

    public synchronized void invalidate(K key) { entries.remove(key); }

    private record Entry<V>(V value, long expiresAt) {}
}
