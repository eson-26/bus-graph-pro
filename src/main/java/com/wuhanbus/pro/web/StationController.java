package com.wuhanbus.pro.web;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuhanbus.pro.service.StationService;
import com.wuhanbus.pro.web.dto.RouteSummary;
import com.wuhanbus.pro.web.dto.StationHit;
import com.wuhanbus.pro.web.dto.StationRoutesResponse;
import com.wuhanbus.pro.web.dto.StationSearchResponse;

import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/v1/stations")
@Validated
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping("/search")
    public StationSearchResponse search(@RequestParam @NotBlank String q,
                                        @RequestParam(defaultValue = "20") int limit) {
        List<StationHit> hits = stationService.search(q, limit).stream()
                .map(r -> new StationHit(r.name(), r.routeCount()))
                .toList();
        return new StationSearchResponse(hits);
    }

    @GetMapping("/{name}/routes")
    public StationRoutesResponse routes(@PathVariable String name) {
        List<RouteSummary> routes = stationService.routesThrough(name).stream()
                .map(h -> new RouteSummary(h.no(), h.startStation(), h.endStation()))
                .toList();
        return new StationRoutesResponse(name, routes);
    }
}
