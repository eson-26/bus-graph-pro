package com.wuhanbus.pro.data;

import java.util.List;

/** 导入结果，给启动日志和 admin 接口用。 */
public record ImportReport(int routes, int stations, int warnings, int graphVersion,
                           long millis, List<String> warningMessages) {
}
