package com.wuhanbus.pro.algo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.wuhanbus.pro.data.XlsxImportReader;
import com.wuhanbus.pro.domain.Route;

class GraphTest {

    private static Graph graph;

    @BeforeAll
    static void load() throws Exception {
        List<Route> routes = new XlsxImportReader().read(Path.of("data/wuhan_bus.xlsx")).routes();
        graph = GraphBuilder.build(routes);
    }

    @Test
    void 数据分成四片() {
        assertEquals(List.of(5, 11, 32, 875), graph.componentSizes().stream().sorted().toList());
    }

    @Test
    void 站点与索引规模正确() {
        assertEquals(923, graph.stationCount());
        assertEquals(4, graph.routesThrough("汉口火车站").size());
    }
}
