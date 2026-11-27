package com.wuhanbus.pro.bench;

import java.util.Arrays;

/** 最近秩法百分位：rank = ceil(p/100 * n)，取第 rank 个（1-based）。 */
public final class Percentiles {

    private Percentiles() {
    }

    public static long of(long[] samples, double p) {
        if (samples == null || samples.length == 0) {
            return 0;
        }
        long[] sorted = samples.clone();
        Arrays.sort(sorted);

        double clamped = Math.max(0, Math.min(100, p));
        int rank = (int) Math.ceil(clamped / 100.0 * sorted.length);
        int index = Math.max(0, Math.min(sorted.length - 1, rank - 1));
        return sorted[index];
    }
}
