package com.wuhanbus.pro.web.dto;

import java.util.List;
import java.util.Map;

public record StatsResponse(int routeCount, int stationCount, List<Integer> componentSizes,
                            int graphVersion, Map<String, Long> cacheStats) {
}
