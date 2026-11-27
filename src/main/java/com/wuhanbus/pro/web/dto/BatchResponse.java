package com.wuhanbus.pro.web.dto;

import java.util.List;

public record BatchResponse(List<BatchItemResponse> results) {
}
