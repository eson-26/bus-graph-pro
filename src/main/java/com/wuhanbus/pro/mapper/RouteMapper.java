package com.wuhanbus.pro.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.wuhanbus.pro.data.RouteHeader;
import com.wuhanbus.pro.data.RouteInsertRow;
import com.wuhanbus.pro.data.RouteStationRow;

public interface RouteMapper {

    List<RouteHeader> findRouteHeaders();

    List<RouteStationRow> findRouteStations();

    RouteHeader findRouteByNo(@Param("no") String no);

    List<RouteStationRow> findStationsByRouteId(@Param("routeId") String routeId);

    int countRoutes();

    int countStations();

    void deleteAllRouteStations();

    void deleteAllRoutes();

    void insertRoutes(@Param("list") List<RouteInsertRow> rows);

    void insertRouteStations(@Param("list") List<RouteStationRow> rows);
}
