package com.wuhanbus.pro.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MetaApiTest extends ApiTestSupport {

    @Test
    void 统计信息正确() throws Exception {
        mvc.perform(get("/api/v1/meta/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routeCount").value(65))
                .andExpect(jsonPath("$.stationCount").value(923))
                .andExpect(jsonPath("$.graphVersion").value(1))
                .andExpect(jsonPath("$.componentSizes", hasItem(875)));
    }
}
