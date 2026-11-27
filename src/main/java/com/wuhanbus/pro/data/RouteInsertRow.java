package com.wuhanbus.pro.data;

/** 写入 route 表的一行。 */
public record RouteInsertRow(String id, String no, String startStation, String endStation, int stationCount) {
}
