package com.example.ecommerce.service.cache;

import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;

class BoundedReferenceCacheTest {
    @Test void expiresInvalidatesAndEvictsLeastRecentlyUsedValues() {
        Clock clock = org.mockito.Mockito.mock(Clock.class);
        org.mockito.Mockito.when(clock.millis()).thenReturn(0L);
        var cache = new BoundedReferenceCache<String,String>(true,Duration.ofSeconds(1),2,clock);
        assertThat(cache.get("a",()->"first")).isEqualTo("first");
        assertThat(cache.get("a",()->"second")).isEqualTo("first");
        cache.get("b",()->"b"); cache.get("a",()->"unused"); cache.get("c",()->"c");
        assertThat(cache.get("b",()->"new-b")).isEqualTo("new-b");
        org.mockito.Mockito.when(clock.millis()).thenReturn(1000L);
        assertThat(cache.get("b",()->"expired-b")).isEqualTo("expired-b");
        cache.invalidate("b");
        assertThat(cache.get("b",()->"invalidated-b")).isEqualTo("invalidated-b");
    }

    @Test void concurrentMissLoadsOnceAndFailuresAreRetried() throws Exception {
        var cache = new BoundedReferenceCache<String,String>(true,Duration.ofMinutes(1),2,Clock.systemUTC());
        AtomicInteger reads = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            var jobs = java.util.stream.IntStream.range(0,8).mapToObj(i -> pool.submit(() -> cache.get("same",()->{
                reads.incrementAndGet(); return "value";
            }))).toList();
            for(var job:jobs) assertThat(job.get(2,TimeUnit.SECONDS)).isEqualTo("value");
        }
        assertThat(reads.get()).isEqualTo(1);
        assertThatThrownBy(()->cache.get("bad",()->{throw new IllegalStateException();})).isInstanceOf(IllegalStateException.class);
        assertThat(cache.get("bad",()->"recovered")).isEqualTo("recovered");
    }

    @Test void disabledCacheAlwaysReadsSource() {
        var cache = new BoundedReferenceCache<String,Integer>(false,Duration.ofMinutes(1),2,Clock.systemUTC());
        AtomicInteger reads = new AtomicInteger();
        assertThat(cache.get("a",reads::incrementAndGet)).isEqualTo(1);
        assertThat(cache.get("a",reads::incrementAndGet)).isEqualTo(2);
    }
}
