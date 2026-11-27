package com.wuhanbus.pro.web.dto;

import java.util.List;

public record StationRoutesResponse(String station, List<RouteSummary> routes) {
}
