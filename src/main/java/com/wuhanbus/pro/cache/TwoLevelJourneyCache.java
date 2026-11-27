package com.wuhanbus.pro.cache;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * L1 Caffeine + L2 Redis。
 *
 * <p>Redis 出问题时降级成 miss，绝不让缓存故障把查询接口打成 500。
 * 空结果也缓存（短 TTL），避免反复算“不连通”的查询。
 */
@Service
public class TwoLevelJourneyCache implements JourneyCache {

    private static final Logger log = LoggerFactory.getLogger(TwoLevelJourneyCache.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meter;
    private final Cache<String, CachedJourney> l1;
    private final long l2TtlSeconds;
    private final long emptyTtlSeconds;

    private final LongAdder l1Hit = new LongAdder();
    private final LongAdder l1Miss = new LongAdder();
    private final LongAdder l2Hit = new LongAdder();
    private final LongAdder l2Miss = new LongAdder();
    private final LongAdder errors = new LongAdder();

    public TwoLevelJourneyCache(
            StringRedisTemplate redis,
            ObjectMapper objectMapper,
            MeterRegistry meter,
            @Value("${app.cache.l1-max-size:10000}") long l1MaxSize,
            @Value("${app.cache.l1-ttl-seconds:600}") long l1TtlSeconds,
            @Value("${app.cache.l2-ttl-seconds:1800}") long l2TtlSeconds,
            @Value("${app.cache.empty-ttl-seconds:60}") long emptyTtlSeconds) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.meter = meter;
        this.l2TtlSeconds = l2TtlSeconds;
        this.emptyTtlSeconds = emptyTtlSeconds;
        this.l1 = Caffeine.newBuilder()
                .maximumSize(l1MaxSize)
                .recordStats()
                .expireAfter(new Expiry<String, CachedJourney>() {
                    @Override
                    public long expireAfterCreate(String key, CachedJourney value, long currentTime) {
                        return ttlNanos(value);
                    }

                    @Override
                    public long expireAfterUpdate(String key, CachedJourney value,
                                                  long currentTime, long currentDuration) {
                        return ttlNanos(value);
                    }

                    @Override
                    public long expireAfterRead(String key, CachedJourney value,
                                                long currentTime, long currentDuration) {
                        return currentDuration;
                    }

                    private long ttlNanos(CachedJourney value) {
                        return Duration.ofSeconds(value.found() ? l1TtlSeconds : emptyTtlSeconds).toNanos();
                    }
                })
                .build();
    }

    @Override
    public Optional<CachedJourney> get(String key) {
        CachedJourney local = l1.getIfPresent(key);
        if (local != null) {
            l1Hit.increment();
            meter.counter("bus.cache.l1.hit").increment();
            return Optional.of(local);
        }
        l1Miss.increment();
        meter.counter("bus.cache.l1.miss").increment();

        try {
            String json = redis.opsForValue().get(key);
            if (json == null) {
                l2Miss.increment();
                meter.counter("bus.cache.l2.miss").increment();
                return Optional.empty();
            }
            CachedJourney value = objectMapper.readValue(json, CachedJourney.class);
            l2Hit.increment();
            meter.counter("bus.cache.l2.hit").increment();
            l1.put(key, value);
            return Optional.of(value);
        } catch (RuntimeException | JsonProcessingException e) {
            countError();
            log.warn("Redis 缓存读取失败，降级为 miss: {}", e.toString());
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, CachedJourney value) {
        l1.put(key, value);
        try {
            long ttl = value.found()
                    ? l2TtlSeconds
                    : emptyTtlSeconds + ThreadLocalRandom.current().nextLong(0, 61);
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), Duration.ofSeconds(ttl));
        } catch (RuntimeException | JsonProcessingException e) {
            countError();
            log.warn("Redis 缓存写入失败，忽略: {}", e.toString());
        }
    }

    @Override
    public void clearL1() {
        l1.invalidateAll();
    }

    @Override
    public Map<String, Long> stats() {
        Map<String, Long> stats = new LinkedHashMap<>();
        stats.put("l1.hit", l1Hit.sum());
        stats.put("l1.miss", l1Miss.sum());
        stats.put("l2.hit", l2Hit.sum());
        stats.put("l2.miss", l2Miss.sum());
        stats.put("error", errors.sum());
        return stats;
    }

    private void countError() {
        errors.increment();
        meter.counter("bus.cache.error").increment();
    }
}
