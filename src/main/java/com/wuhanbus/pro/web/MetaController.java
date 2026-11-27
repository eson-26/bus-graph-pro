package com.wuhanbus.pro.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuhanbus.pro.service.BusStats;
import com.wuhanbus.pro.service.StationService;
import com.wuhanbus.pro.web.dto.StatsResponse;

@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    private final StationService stationService;

    public MetaController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping("/stats")
    public StatsResponse stats() {
        BusStats stats = stationService.stats();
        return new StatsResponse(stats.routeCount(), stats.stationCount(),
                stats.componentSizes(), stats.graphVersion(), stats.cacheStats());
    }
}
