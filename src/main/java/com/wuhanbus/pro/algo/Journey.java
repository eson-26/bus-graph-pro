package com.wuhanbus.pro.algo;

import java.util.List;

/** 一条完整方案：若干段首尾相接的乘车记录。 */
public record Journey(List<Leg> legs) {

    public Journey {
        legs = List.copyOf(legs);
    }

    public int transfers() {
        return legs.isEmpty() ? 0 : legs.size() - 1;
    }

    public int totalStops() {
        return legs.stream().mapToInt(Leg::stops).sum();
    }
}
