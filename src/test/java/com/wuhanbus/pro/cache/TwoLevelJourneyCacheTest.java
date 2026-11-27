package com.wuhanbus.pro.cache;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wuhanbus.pro.service.JourneyResult;
import com.wuhanbus.pro.service.LegResult;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class TwoLevelJourneyCacheTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final SimpleMeterRegistry meter = new SimpleMeterRegistry();

    @Test
    void 第二次查询命中L1() {
        TwoLevelJourneyCache cache = cacheWithFakeRedis(new HashMap<>());

        assertTrue(cache.get("k").isEmpty());
        cache.put("k", CachedJourney.found(sample()));
        assertTrue(cache.get("k").isPresent());

        Map<String, Long> stats = cache.stats();
        assertEquals(1, stats.get("l1.miss"));
        assertEquals(1, stats.get("l1.hit"));
    }

    @Test
    void 清掉L1后命中L2() {
        TwoLevelJourneyCache cache = cacheWithFakeRedis(new HashMap<>());

        cache.put("k", CachedJourney.found(sample()));
        cache.clearL1();

        var hit = cache.get("k");
        assertTrue(hit.isPresent());
        assertTrue(hit.get().found());
        assertEquals(1, cache.stats().get("l2.hit"));
    }

    @Test
    void 空结果也会缓存() {
        TwoLevelJourneyCache cache = cacheWithFakeRedis(new HashMap<>());

        cache.put("k", CachedJourney.notFound());
        cache.clearL1();

        var hit = cache.get("k").orElseThrow();
        assertFalse(hit.found());
    }

    @Test
    void Redis故障时降级不抛异常() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("down"));

        TwoLevelJourneyCache cache = new TwoLevelJourneyCache(
                redis, mapper, meter, 100, 600, 1800, 60);

        assertTrue(cache.get("k").isEmpty());
        assertDoesNotThrow(() -> cache.put("k", CachedJourney.found(sample())));
        assertTrue(cache.stats().get("error") >= 2);
    }

    private TwoLevelJourneyCache cacheWithFakeRedis(Map<String, String> store) {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> ops = mock(ValueOperations.class);

        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenAnswer(inv -> store.get(inv.getArgument(0)));
        doAnswer(inv -> {
            store.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(ops).set(anyString(), anyString(), any(Duration.class));

        return new TwoLevelJourneyCache(redis, mapper, meter, 100, 600, 1800, 60);
    }

    private static JourneyResult sample() {
        return new JourneyResult("甲站", "乙站",
                List.of(new LegResult("1路", "甲站", "乙站", 2)), 1);
    }
}
