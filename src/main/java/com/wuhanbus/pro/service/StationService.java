package com.wuhanbus.pro.service;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.wuhanbus.pro.data.RouteHeader;
import com.wuhanbus.pro.data.RouteStationRow;
import com.wuhanbus.pro.data.StationCountRow;
import com.wuhanbus.pro.mapper.RouteMapper;
import com.wuhanbus.pro.mapper.StationMapper;
import com.wuhanbus.pro.support.ApiException;
import com.wuhanbus.pro.support.ErrorCode;

@Service
public class StationService {

    private final StationMapper stationMapper;
    private final RouteMapper routeMapper;
    private final GraphHolder graphHolder;

    public StationService(StationMapper stationMapper, RouteMapper routeMapper, GraphHolder graphHolder) {
        this.stationMapper = stationMapper;
        this.routeMapper = routeMapper;
        this.graphHolder = graphHolder;
    }

    public List<StationCountRow> search(String q, int limit) {
        if (q == null || q.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_PARAM, "q 不能为空");
        }
        int capped = Math.max(1, Math.min(100, limit));
        String escaped = com.wuhanbus.pro.support.LikeEscaper.escape(q.trim());
        return stationMapper.search(escaped + "%", "%" + escaped + "%", capped);
    }

    public List<RouteHeader> routesThrough(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_PARAM, "站名不能为空");
        }
        if (!graphHolder.current().graph().hasStation(name)) {
            throw new ApiException(ErrorCode.STATION_NOT_FOUND, "没有这个站：" + name,
                    Map.of("station", name));
        }
        return stationMapper.routesThrough(name);
    }

    public RouteDetail route(String no) {
        RouteHeader header = routeMapper.findRouteByNo(no);
        if (header == null) {
            throw new ApiException(ErrorCode.ROUTE_NOT_FOUND, "没有这条线路：" + no,
                    Map.of("routeNo", no));
        }
        List<String> stations = routeMapper.findStationsByRouteId(header.id()).stream()
                .map(RouteStationRow::stationName)
                .toList();
        return new RouteDetail(header.no(), header.startStation(), header.endStation(), stations);
    }

    public BusStats stats() {
        GraphSnapshot snapshot = graphHolder.current();
        return new BusStats(
                routeMapper.countRoutes(),
                snapshot.graph().stationCount(),
                snapshot.graph().componentSizes(),
                snapshot.version(),
                Map.of());
    }
}
