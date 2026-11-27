package com.wuhanbus.pro.service;

import java.util.List;
import java.util.Map;

public record BusStats(int routeCount, int stationCount, List<Integer> componentSizes,
                       int graphVersion, Map<String, Long> cacheStats) {
}
