package com.wuhanbus.pro.cache;

import com.wuhanbus.pro.service.JourneyResult;

/** 缓存值：found=false 表示「查过，确实没有路」，用于防止重复计算和缓存穿透。 */
public record CachedJourney(boolean found, JourneyResult journey) {

    public static CachedJourney found(JourneyResult journey) {
        return new CachedJourney(true, journey);
    }

    public static CachedJourney notFound() {
        return new CachedJourney(false, null);
    }
}
