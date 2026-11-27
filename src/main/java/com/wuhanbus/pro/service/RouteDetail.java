package com.wuhanbus.pro.service;

import java.util.List;

public record RouteDetail(String no, String startStation, String endStation, List<String> stations) {
}
