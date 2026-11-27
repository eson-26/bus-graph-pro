package com.wuhanbus.pro.config;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.wuhanbus.pro.data.ImportReport;
import com.wuhanbus.pro.mapper.RouteMapper;
import com.wuhanbus.pro.service.GraphHolder;
import com.wuhanbus.pro.service.GraphLoader;
import com.wuhanbus.pro.service.GraphSnapshot;
import com.wuhanbus.pro.service.ImportService;
import com.wuhanbus.pro.service.LoadedGraph;

/** 启动时：库空且允许自动导入 → 导入；否则从库加载图。 */
@Component
public class DataBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataBootstrap.class);

    private final RouteMapper routeMapper;
    private final ImportService importService;
    private final GraphLoader graphLoader;
    private final GraphHolder graphHolder;
    private final AppProperties properties;

    public DataBootstrap(RouteMapper routeMapper, ImportService importService, GraphLoader graphLoader,
                         GraphHolder graphHolder, AppProperties properties) {
        this.routeMapper = routeMapper;
        this.importService = importService;
        this.graphLoader = graphLoader;
        this.graphHolder = graphHolder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (routeMapper.countRoutes() == 0 && properties.importAuto()) {
            ImportReport report = importService.importFrom(Path.of(properties.dataPath()), "bootstrap");
            log.info("空库自动导入完成: {} 线路 / {} 站, graphVersion={}",
                    report.routes(), report.stations(), report.graphVersion());
            return;
        }

        LoadedGraph loaded = graphLoader.load();
        graphHolder.replace(new GraphSnapshot(loaded.graph(), loaded.version()));
        log.info("内存图加载完成: {} 个站, graphVersion={}",
                loaded.graph().stationCount(), loaded.version());
    }
}
