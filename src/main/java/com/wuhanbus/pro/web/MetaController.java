package com.wuhanbus.pro.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuhanbus.pro.cache.JourneyCache;
import com.wuhanbus.pro.service.BusStats;
import com.wuhanbus.pro.service.StationService;
import com.wuhanbus.pro.web.dto.StatsResponse;

@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

    private final StationService stationService;
    private final JourneyCache journeyCache;

    public MetaController(StationService stationService, JourneyCache journeyCache) {
        this.stationService = stationService;
        this.journeyCache = journeyCache;
    }

    @GetMapping("/stats")
    public StatsResponse stats() {
        BusStats stats = stationService.stats();
        return new StatsResponse(stats.routeCount(), stats.stationCount(),
                stats.componentSizes(), stats.graphVersion(), journeyCache.stats());
    }
}
