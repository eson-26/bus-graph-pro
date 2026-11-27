package com.wuhanbus.pro.cache;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.wuhanbus.pro.algo.QueryOptions;

/** 缓存 key 带 graphVersion：重新导入后版本变化，旧 key 自然不再被使用。 */
public final class JourneyKey {

    private JourneyKey() {
    }

    public static String of(String from, String to, QueryOptions options, int version) {
        String maxTransfers = options.maxTransfers() == null ? "-1" : options.maxTransfers().toString();
        String maxStops = options.maxStops() == null ? "-1" : options.maxStops().toString();
        return "bus:journey:v" + version
                + ":" + enc(from)
                + ":" + enc(to)
                + ":" + maxTransfers
                + ":" + maxStops
                + ":" + options.preference().name();
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
