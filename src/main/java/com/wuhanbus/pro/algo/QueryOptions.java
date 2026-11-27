package com.wuhanbus.pro.algo;

/**
 * 查询约束与偏好。两个上限为 null 表示不限制。
 */
public record QueryOptions(Integer maxTransfers, Integer maxStops, Preference preference) {

    public QueryOptions {
        if (maxTransfers != null && maxTransfers < 0) {
            throw new IllegalArgumentException("maxTransfers 不能为负");
        }
        if (maxStops != null && maxStops < 0) {
            throw new IllegalArgumentException("maxStops 不能为负");
        }
        if (preference == null) {
            preference = Preference.TRANSFERS;
        }
    }

    public static QueryOptions defaults() {
        return new QueryOptions(null, null, Preference.TRANSFERS);
    }
}
