package com.wuhanbus.pro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.wuhanbus.pro.config.BatchProperties;
import com.wuhanbus.pro.support.ApiException;
import com.wuhanbus.pro.support.ErrorCode;
import com.wuhanbus.pro.web.dto.BatchItemResponse;
import com.wuhanbus.pro.web.dto.JourneyQuery;

class BatchQueryServiceTest {

    private final JourneyService journeyService = mock(JourneyService.class);
    private final BatchQueryService service = new BatchQueryService(
            journeyService, BatchProperties.of(200, 4));

    @AfterEach
    void close() {
        service.close();
    }

    @Test
    void 批量结果顺序与串行一致() {
        when(journeyService.query(anyString(), anyString(), any()))
                .thenAnswer(inv -> {
                    String from = inv.getArgument(0);
                    String to = inv.getArgument(1);
                    return new JourneyResult(from, to,
                            List.of(new LegResult("1路", from, to, 1)), 1);
                });

        List<JourneyQuery> queries = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            queries.add(new JourneyQuery("A" + i, "B" + i, null, null, null));
        }

        List<BatchItemResponse> results = service.queryAll(queries);

        assertEquals(50, results.size());
        for (int i = 0; i < 50; i++) {
            assertEquals(i, results.get(i).index());
            assertEquals("OK", results.get(i).status());
            assertEquals("A" + i, results.get(i).journey().from());
            assertEquals("B" + i, results.get(i).journey().to());
        }
    }

    @Test
    void 单条异常不拖垮整批() {
        when(journeyService.query(anyString(), anyString(), any()))
                .thenAnswer(inv -> {
                    String from = inv.getArgument(0);
                    String to = inv.getArgument(1);
                    if (from.equals("坏")) {
                        throw new ApiException(ErrorCode.STATION_NOT_FOUND, "没有这个站",
                                Map.of("station", "坏"));
                    }
                    return new JourneyResult(from, to,
                            List.of(new LegResult("1路", from, to, 1)), 1);
                });

        List<BatchItemResponse> results = service.queryAll(List.of(
                new JourneyQuery("好1", "好2", null, null, null),
                new JourneyQuery("坏", "好2", null, null, null),
                new JourneyQuery("好3", "好4", null, null, null)));

        assertEquals(3, results.size());
        assertEquals("OK", results.get(0).status());
        assertEquals("ERROR", results.get(1).status());
        assertEquals("STATION_NOT_FOUND", results.get(1).error().code());
        assertEquals("OK", results.get(2).status());
    }

    @Test
    void 超过最大批量抛参数错误() {
        List<JourneyQuery> queries = new ArrayList<>();
        for (int i = 0; i < 201; i++) {
            queries.add(new JourneyQuery("A", "B", null, null, null));
        }

        ApiException e = assertThrows(ApiException.class, () -> service.queryAll(queries));
        assertEquals(ErrorCode.INVALID_PARAM, e.code());
    }
}
