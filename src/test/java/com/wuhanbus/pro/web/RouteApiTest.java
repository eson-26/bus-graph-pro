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
class RouteApiTest extends ApiTestSupport {

    @Test
    void 线路详情包含站序() throws Exception {
        var result = mvc.perform(get("/api/v1/routes/{no}", "10路"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.no").value("10路"))
                .andExpect(jsonPath("$.stations.length()").value(org.hamcrest.Matchers.greaterThan(1)))
                .andReturn();

        JsonNode body = new ObjectMapper().readTree(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertEquals(body.get("startStation").asText(), body.at("/stations/0").asText());
    }

    @Test
    void 未知线路返回404() throws Exception {
        mvc.perform(get("/api/v1/routes/{no}", "999路"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROUTE_NOT_FOUND"));
    }
}
