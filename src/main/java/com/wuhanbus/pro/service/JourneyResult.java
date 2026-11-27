package com.wuhanbus.pro.service;

import java.util.List;

public record JourneyResult(String from, String to, List<LegResult> legs, int graphVersion) {

    public JourneyResult {
        legs = List.copyOf(legs);
    }

    public int transfers() {
        return legs.isEmpty() ? 0 : legs.size() - 1;
    }

    public int totalStops() {
        return legs.stream().mapToInt(LegResult::stops).sum();
    }
}
