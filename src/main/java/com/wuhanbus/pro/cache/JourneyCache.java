package com.wuhanbus.pro.cache;

import java.util.Map;
import java.util.Optional;

public interface JourneyCache {

    Optional<CachedJourney> get(String key);

    void put(String key, CachedJourney value);

    void clearL1();

    Map<String, Long> stats();
}
