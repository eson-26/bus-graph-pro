package com.wuhanbus.pro.web.dto;

import java.util.List;

public record RouteDetailResponse(String no, String startStation, String endStation,
                                  List<String> stations) {
}
