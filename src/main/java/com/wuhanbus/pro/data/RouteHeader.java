package com.wuhanbus.pro.data;

/** route 表的表头信息（不含站序）。 */
public record RouteHeader(String id, String no, String startStation, String endStation) {
}
