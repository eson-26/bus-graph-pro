package com.wuhanbus.pro.data;

import java.util.List;

import com.wuhanbus.pro.domain.Route;

/** xlsx 读取结果：线路、警告、原始行数、被跳过的行数。 */
public record ParsedData(List<Route> routes, List<String> warnings, int rawRows, int skippedRows) {
}
