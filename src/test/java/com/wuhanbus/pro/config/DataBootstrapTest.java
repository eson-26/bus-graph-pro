package com.wuhanbus.pro.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.wuhanbus.pro.algo.GraphBuilder;
import com.wuhanbus.pro.data.ImportReport;
import com.wuhanbus.pro.mapper.RouteMapper;
import com.wuhanbus.pro.service.GraphHolder;
import com.wuhanbus.pro.service.GraphLoader;
import com.wuhanbus.pro.service.ImportService;
import com.wuhanbus.pro.service.LoadedGraph;

@ExtendWith(MockitoExtension.class)
class DataBootstrapTest {

    @Mock
    private RouteMapper routeMapper;
    @Mock
    private ImportService importService;
    @Mock
    private GraphLoader graphLoader;
    @Mock
    private GraphHolder graphHolder;

    private final AppProperties props = AppProperties.of("data/wuhan_bus.xlsx", true, "");

    @Test
    void 空库时触发导入() throws Exception {
        when(routeMapper.countRoutes()).thenReturn(0);
        when(importService.importFrom(any(), anyString()))
                .thenReturn(new ImportReport(0, 0, 0, 1, 0, List.of()));

        new DataBootstrap(routeMapper, importService, graphLoader, graphHolder, props).run(null);

        verify(importService).importFrom(Path.of("data/wuhan_bus.xlsx"), "bootstrap");
        verifyNoInteractions(graphLoader);
    }

    @Test
    void 非空库时只加载() throws Exception {
        when(routeMapper.countRoutes()).thenReturn(65);
        when(graphLoader.load()).thenReturn(new LoadedGraph(GraphBuilder.build(List.of()), 3));

        new DataBootstrap(routeMapper, importService, graphLoader, graphHolder, props).run(null);

        verify(graphLoader).load();
        verify(graphHolder).replace(any());
        verifyNoInteractions(importService);
    }
}
