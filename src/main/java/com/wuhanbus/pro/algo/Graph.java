package com.wuhanbus.pro.algo;

import java.util.List;
import java.util.Map;

import com.wuhanbus.pro.domain.Route;

/** 不可变的内存图：站名 -> 经过它的线路，外加连通分量大小。 */
public final class Graph {

    private final Map<String, List<Route>> stationToRoutes;
    private final List<String> stationNames;
    private final List<Integer> componentSizes;

    Graph(Map<String, List<Route>> stationToRoutes, List<String> stationNames, List<Integer> componentSizes) {
        this.stationToRoutes = stationToRoutes;
        this.stationNames = stationNames;
        this.componentSizes = componentSizes;
    }

    public List<Route> routesThrough(String station) {
        return stationToRoutes.getOrDefault(station, List.of());
    }

    public boolean hasStation(String station) {
        return stationToRoutes.containsKey(station);
    }

    public int stationCount() {
        return stationToRoutes.size();
    }

    public List<String> stationNames() {
        return stationNames;
    }

    /** 每个连通分量的站点数，升序。 */
    public List<Integer> componentSizes() {
        return componentSizes;
    }
}
