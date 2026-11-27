package com.wuhanbus.pro.support;

/** 统一错误码，每码带 HTTP 状态。 */
public enum ErrorCode {
    INVALID_PARAM(400),
    SAME_STATION(400),
    UNAUTHORIZED(403),
    STATION_NOT_FOUND(404),
    NO_PATH(404),
    ROUTE_NOT_FOUND(404),
    NOT_FOUND(404),
    INTERNAL_ERROR(500);

    private final int status;

    ErrorCode(int status) {
        this.status = status;
    }

    public int status() {
        return status;
    }
}
