package com.wuhanbus.pro.web;

import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import com.wuhanbus.pro.mapper.AppMetaMapper;
import com.wuhanbus.pro.mapper.RouteMapper;
import com.wuhanbus.pro.service.ImportService;

/** API 测试公共底座：每个用例前把真实数据重新导入一次，保证计数和版本可预测。 */
abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ImportService importService;
    @Autowired
    protected RouteMapper routeMapper;
    @Autowired
    protected AppMetaMapper appMetaMapper;

    @BeforeEach
    void resetData() throws Exception {
        routeMapper.deleteAllRouteStations();
        routeMapper.deleteAllRoutes();
        appMetaMapper.put("graph_version", "0");
        importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");
    }
}
