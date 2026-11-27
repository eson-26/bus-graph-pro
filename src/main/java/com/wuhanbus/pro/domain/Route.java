package com.wuhanbus.pro.domain;

import java.util.List;

/**
 * 一条公交线路。stations 是站序，下标 0 是起点站。
 *
 * <p>数据里每条线路只有上行方向，查找时把线路当成无向：能从前坐到后，也能从后坐到前。
 */
public record Route(String id, String no, String startStation, String endStation, List<String> stations) {

    public int indexOf(String station) {
        return stations.indexOf(station);
    }

    public boolean contains(String station) {
        return stations.contains(station);
    }

    /** 从 a 坐到 b 经过几站（含 b，不含 a）。站名不在线路上时报错，避免静默算错。 */
    public int stopCount(String a, String b) {
        int i = indexOf(a);
        int j = indexOf(b);
        if (i < 0 || j < 0) {
            throw new IllegalArgumentException("站点不在线路上: " + a + " / " + b);
        }
        return Math.abs(i - j);
    }

    public int size() {
        return stations.size();
    }
}
