package com.wuhanbus.pro.web.dto;

import com.wuhanbus.pro.algo.Preference;

public record JourneyQuery(String from, String to, Integer maxTransfers, Integer maxStops,
                           Preference preference) {
}
