package com.wuhanbus.pro.web.dto;

public record BatchItemResponse(int index, String status, JourneyResponse journey, ErrorResponse error) {
}
