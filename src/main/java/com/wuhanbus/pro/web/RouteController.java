package com.wuhanbus.pro.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuhanbus.pro.service.RouteDetail;
import com.wuhanbus.pro.service.StationService;
import com.wuhanbus.pro.web.dto.RouteDetailResponse;

@RestController
@RequestMapping("/api/v1/routes")
public class RouteController {

    private final StationService stationService;

    public RouteController(StationService stationService) {
        this.stationService = stationService;
    }

    @GetMapping("/{no}")
    public RouteDetailResponse detail(@PathVariable String no) {
        RouteDetail detail = stationService.route(no);
        return new RouteDetailResponse(detail.no(), detail.startStation(),
                detail.endStation(), detail.stations());
    }
}
