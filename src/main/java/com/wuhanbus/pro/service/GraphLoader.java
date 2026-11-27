package com.wuhanbus.pro.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;

import com.wuhanbus.pro.algo.GraphBuilder;
import com.wuhanbus.pro.data.RouteHeader;
import com.wuhanbus.pro.data.RouteStationRow;
import com.wuhanbus.pro.domain.Route;
import com.wuhanbus.pro.mapper.AppMetaMapper;
import com.wuhanbus.pro.mapper.RouteMapper;

/** 从数据库重建内存图。 */
@Service
public class GraphLoader {

    private final RouteMapper routeMapper;
    private final AppMetaMapper appMetaMapper;

    public GraphLoader(RouteMapper routeMapper, AppMetaMapper appMetaMapper) {
        this.routeMapper = routeMapper;
        this.appMetaMapper = appMetaMapper;
    }

    public LoadedGraph load() {
        List<RouteHeader> headers = routeMapper.findRouteHeaders();
        List<RouteStationRow> rows = routeMapper.findRouteStations();

        Map<String, TreeMap<Integer, String>> grouped = new LinkedHashMap<>();
        for (RouteStationRow row : rows) {
            grouped.computeIfAbsent(row.routeId(), k -> new TreeMap<>()).put(row.seq(), row.stationName());
        }

        List<Route> routes = headers.stream()
                .map(h -> new Route(h.id(), h.no(), h.startStation(), h.endStation(),
                        List.copyOf(grouped.getOrDefault(h.id(), new TreeMap<>()).values())))
                .toList();

        String stored = appMetaMapper.get("graph_version");
        int version = stored == null ? 0 : Integer.parseInt(stored);
        return new LoadedGraph(GraphBuilder.build(routes), version);
    }
}
