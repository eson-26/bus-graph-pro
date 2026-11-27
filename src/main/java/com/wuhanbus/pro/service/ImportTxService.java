package com.wuhanbus.pro.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wuhanbus.pro.data.RouteInsertRow;
import com.wuhanbus.pro.data.RouteStationRow;
import com.wuhanbus.pro.domain.Route;
import com.wuhanbus.pro.mapper.AppMetaMapper;
import com.wuhanbus.pro.mapper.ImportLogMapper;
import com.wuhanbus.pro.mapper.RouteMapper;

/** 只负责数据库替换，是一个事务；内存图切换在事务提交后由 ImportService 做。 */
@Service
public class ImportTxService {

    private static final Logger log = LoggerFactory.getLogger(ImportTxService.class);
    private static final int CHUNK = 500;

    private final RouteMapper routeMapper;
    private final ImportLogMapper importLogMapper;
    private final AppMetaMapper appMetaMapper;
    private final ObjectMapper objectMapper;

    public ImportTxService(RouteMapper routeMapper, ImportLogMapper importLogMapper,
                           AppMetaMapper appMetaMapper, ObjectMapper objectMapper) {
        this.routeMapper = routeMapper;
        this.importLogMapper = importLogMapper;
        this.appMetaMapper = appMetaMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public int replaceAll(List<Route> routes, String sourceFile, List<String> warnings) {
        routeMapper.deleteAllRouteStations();
        routeMapper.deleteAllRoutes();

        List<RouteInsertRow> headers = routes.stream()
                .map(r -> new RouteInsertRow(r.id(), r.no(), r.startStation(), r.endStation(), r.size()))
                .collect(Collectors.toList());
        insertInChunks(headers, routeMapper::insertRoutes);

        List<RouteStationRow> stationRows = new ArrayList<>();
        for (Route r : routes) {
            for (int i = 0; i < r.stations().size(); i++) {
                stationRows.add(new RouteStationRow(r.id(), i + 1, r.stations().get(i)));
            }
        }
        insertInChunks(stationRows, routeMapper::insertRouteStations);

        int stationCount = (int) routes.stream()
                .flatMap(r -> r.stations().stream())
                .distinct()
                .count();
        importLogMapper.insert(sourceFile, LocalDateTime.now(), routes.size(), stationCount, toJson(warnings));

        String stored = appMetaMapper.get("graph_version");
        int version = (stored == null ? 0 : Integer.parseInt(stored)) + 1;
        appMetaMapper.put("graph_version", String.valueOf(version));
        return version;
    }

    private static <T> void insertInChunks(List<T> rows, java.util.function.Consumer<List<T>> inserter) {
        for (int i = 0; i < rows.size(); i += CHUNK) {
            inserter.accept(rows.subList(i, Math.min(rows.size(), i + CHUNK)));
        }
    }

    private String toJson(List<String> warnings) {
        try {
            return objectMapper.writeValueAsString(warnings);
        } catch (JsonProcessingException e) {
            log.warn("警告列表序列化失败，写成空数组", e);
            return "[]";
        }
    }
}
