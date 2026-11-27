package com.wuhanbus.pro.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** threads=0 表示按 CPU 核数自动定。 */
@ConfigurationProperties(prefix = "app.batch")
public record BatchProperties(int maxSize, int threads) {

    public BatchProperties {
        if (maxSize <= 0) {
            maxSize = 200;
        }
        if (threads < 0) {
            threads = 0;
        }
    }

    public static BatchProperties of(int maxSize, int threads) {
        return new BatchProperties(maxSize, threads);
    }
}
