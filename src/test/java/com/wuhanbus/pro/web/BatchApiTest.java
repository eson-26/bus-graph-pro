package com.wuhanbus.pro.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BatchApiTest extends ApiTestSupport {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void 批量查询按顺序返回() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("queries", List.of(
                Map.of("from", "汉口火车站", "to", "武昌火车站综合体站"),
                Map.of("from", "汉口火车站", "to", "汉口北大道轨道1号线汉口北站"))));

        mvc.perform(post("/api/v1/journeys/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results.length()").value(2))
                .andExpect(jsonPath("$.results[0].status").value("OK"))
                .andExpect(jsonPath("$.results[0].journey.transfers").value(0))
                .andExpect(jsonPath("$.results[1].status").value("OK"))
                .andExpect(jsonPath("$.results[1].journey.transfers").value(1));
    }

    @Test
    void 单条非法不拖垮整批() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("queries", List.of(
                Map.of("from", "汉口火车站", "to", "武昌火车站综合体站"),
                Map.of("from", "这个站名肯定不存在", "to", "汉口火车站"),
                Map.of("from", "汉口火车站", "to", "汉口北大道轨道1号线汉口北站"))));

        mvc.perform(post("/api/v1/journeys/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results.length()").value(3))
                .andExpect(jsonPath("$.results[0].status").value("OK"))
                .andExpect(jsonPath("$.results[1].status").value("ERROR"))
                .andExpect(jsonPath("$.results[1].error.code").value("STATION_NOT_FOUND"))
                .andExpect(jsonPath("$.results[2].status").value("OK"));
    }

    @Test
    void 超过最大批量返回400() throws Exception {
        List<Map<String, String>> queries = new ArrayList<>();
        for (int i = 0; i < 201; i++) {
            queries.add(Map.of("from", "汉口火车站", "to", "武昌火车站综合体站"));
        }
        String body = objectMapper.writeValueAsString(Map.of("queries", queries));

        mvc.perform(post("/api/v1/journeys/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }

    @Test
    void 空列表返回400() throws Exception {
        mvc.perform(post("/api/v1/journeys/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"queries\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }
}
