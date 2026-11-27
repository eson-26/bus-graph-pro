package com.wuhanbus.pro.algo;

import com.wuhanbus.pro.domain.Route;

/** 一段：坐 route，从 board 站到 alight 站。 */
public record Leg(Route route, String board, String alight) {

    public int stops() {
        return route.stopCount(board, alight);
    }
}
