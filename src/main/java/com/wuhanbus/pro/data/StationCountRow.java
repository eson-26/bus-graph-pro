package com.wuhanbus.pro.data;

/** 站名搜索结果：站名 + 经过它的线路数。 */
public record StationCountRow(String name, int routeCount) {
}
