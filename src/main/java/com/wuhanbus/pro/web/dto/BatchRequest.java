package com.wuhanbus.pro.web.dto;

import java.util.List;

public record BatchRequest(List<JourneyQuery> queries) {
}
