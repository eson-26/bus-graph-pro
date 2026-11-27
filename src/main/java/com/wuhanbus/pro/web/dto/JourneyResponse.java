package com.wuhanbus.pro.web.dto;

import java.util.List;

public record JourneyResponse(String from, String to, int transfers, int totalStops,
                              List<LegResponse> legs, int graphVersion) {
}
