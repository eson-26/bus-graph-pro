package com.wuhanbus.pro.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

class PercentilesTest {

    @Test
    void 百分位用最近秩法() {
        long[] xs = LongStream.rangeClosed(1, 100).toArray();

        assertEquals(50, Percentiles.of(xs, 50));
        assertEquals(95, Percentiles.of(xs, 95));
        assertEquals(99, Percentiles.of(xs, 99));
        assertEquals(100, Percentiles.of(xs, 100));
    }

    @Test
    void 空数组返回0() {
        assertEquals(0, Percentiles.of(new long[0], 95));
    }
}
