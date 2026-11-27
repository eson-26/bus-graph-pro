package com.wuhanbus.pro.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.wuhanbus.pro.mapper.AppMetaMapper;
import com.wuhanbus.pro.mapper.RouteMapper;
import com.wuhanbus.pro.service.GraphHolder;
import com.wuhanbus.pro.service.ImportService;

@SpringBootTest
@ActiveProfiles("test")
class ImportIntegrationTest {

    @Autowired
    private ImportService importService;
    @Autowired
    private RouteMapper routeMapper;
    @Autowired
    private AppMetaMapper appMetaMapper;
    @Autowired
    private GraphHolder holder;

    @BeforeEach
    void clean() {
        routeMapper.deleteAllRouteStations();
        routeMapper.deleteAllRoutes();
        appMetaMapper.put("graph_version", "0");
    }

    @Test
    void 导入真实数据后计数正确() throws Exception {
        ImportReport report = importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");

        assertEquals(65, report.routes());
        assertEquals(923, report.stations());
        assertEquals(1, report.graphVersion());
        assertEquals(65, routeMapper.countRoutes());
        assertEquals(923, routeMapper.countStations());
    }

    @Test
    void 重复导入幂等且版本递增() throws Exception {
        importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");
        ImportReport second = importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");

        assertEquals(65, routeMapper.countRoutes());
        assertEquals(923, routeMapper.countStations());
        assertEquals(2, second.graphVersion());
    }

    @Test
    void 导入后内存图可用() throws Exception {
        importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");

        assertEquals(923, holder.current().graph().stationCount());
        assertEquals(List.of(5, 11, 32, 875), holder.current().graph().componentSizes());
    }
}
