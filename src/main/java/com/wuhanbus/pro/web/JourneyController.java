package com.wuhanbus.pro.web;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuhanbus.pro.algo.Preference;
import com.wuhanbus.pro.algo.QueryOptions;
import com.wuhanbus.pro.service.BatchQueryService;
import com.wuhanbus.pro.service.JourneyResult;
import com.wuhanbus.pro.service.JourneyService;
import com.wuhanbus.pro.web.dto.BatchRequest;
import com.wuhanbus.pro.web.dto.BatchResponse;
import com.wuhanbus.pro.web.dto.JourneyQuery;
import com.wuhanbus.pro.web.dto.JourneyResponse;
import com.wuhanbus.pro.web.dto.LegResponse;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping("/api/v1/journeys")
@Validated
public class JourneyController {

    private final JourneyService journeyService;
    private final BatchQueryService batchQueryService;

    public JourneyController(JourneyService journeyService, BatchQueryService batchQueryService) {
        this.journeyService = journeyService;
        this.batchQueryService = batchQueryService;
    }

    @GetMapping
    public JourneyResponse query(
            @RequestParam @NotBlank String from,
            @RequestParam @NotBlank String to,
            @RequestParam(required = false) @Min(0) Integer maxTransfers,
            @RequestParam(required = false) @Min(0) Integer maxStops,
            @RequestParam(required = false) Preference preference) {

        QueryOptions options = new QueryOptions(maxTransfers, maxStops,
                preference == null ? Preference.TRANSFERS : preference);
        JourneyResult result = journeyService.query(from, to, options);

        List<LegResponse> legs = result.legs().stream()
                .map(l -> new LegResponse(l.routeNo(), l.board(), l.alight(), l.stops()))
                .toList();
        return new JourneyResponse(result.from(), result.to(), result.transfers(),
                result.totalStops(), legs, result.graphVersion());
    }

    @PostMapping("/batch")
    public BatchResponse batch(@RequestBody BatchRequest request) {
        List<JourneyQuery> queries = request == null ? null : request.queries();
        return new BatchResponse(batchQueryService.queryAll(queries));
    }
}
