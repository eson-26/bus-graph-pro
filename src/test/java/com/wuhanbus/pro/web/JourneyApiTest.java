package com.wuhanbus.pro.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JourneyApiTest extends ApiTestSupport {

    @Test
    void 直达返回200和10路() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "汉口火车站")
                        .param("to", "武昌火车站综合体站"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers").value(0))
                .andExpect(jsonPath("$.totalStops", org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.legs[0].routeNo").value("10路"))
                .andExpect(jsonPath("$.graphVersion").value(1));
    }

    @Test
    void 一次换乘首尾相接() throws Exception {
        var result = mvc.perform(get("/api/v1/journeys")
                        .param("from", "汉口火车站")
                        .param("to", "汉口北大道轨道1号线汉口北站"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers").value(1))
                .andExpect(jsonPath("$.legs.length()").value(2))
                .andReturn();

        JsonNode body = new ObjectMapper().readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(body.at("/legs/0/alight").asText(), body.at("/legs/1/board").asText());
    }

    @Test
    void 未知站返回404_STATION_NOT_FOUND() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "这个站名肯定不存在")
                        .param("to", "汉口火车站"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"))
                .andExpect(jsonPath("$.details.station").value("这个站名肯定不存在"));
    }

    @Test
    void 不连通返回404_NO_PATH并带reachable() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "汉口火车站")
                        .param("to", "高新六路康一路站"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NO_PATH"))
                .andExpect(jsonPath("$.details.reachable").value(875))
                .andExpect(jsonPath("$.details.total").value(923));
    }

    @Test
    void 空参数返回400() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "")
                        .param("to", "汉口火车站"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }

    @Test
    void 同站返回400_SAME_STATION() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "汉口火车站")
                        .param("to", "汉口火车站"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAME_STATION"));
    }

    @Test
    void 约束超限返回404_NO_PATH() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "汉口火车站")
                        .param("to", "汉口北大道轨道1号线汉口北站")
                        .param("maxTransfers", "0"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NO_PATH"));
    }

    @Test
    void 负数约束返回400() throws Exception {
        mvc.perform(get("/api/v1/journeys")
                        .param("from", "汉口火车站")
                        .param("to", "武昌火车站综合体站")
                        .param("maxTransfers", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }
}
