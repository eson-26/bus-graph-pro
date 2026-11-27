package com.wuhanbus.pro.data;

import java.time.LocalDateTime;

/** 一次导入的记录。 */
public record ImportLogRow(Long id, String sourceFile, LocalDateTime importedAt,
                           int routeCount, int stationCount, String warnings) {
}
