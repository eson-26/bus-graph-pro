package com.wuhanbus.pro.web;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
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
class StationApiTest extends ApiTestSupport {

    @Test
    void 前缀搜索优先() throws Exception {
        mvc.perform(get("/api/v1/stations/search")
                        .param("q", "汉口")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hits[0].name", startsWith("汉口")))
                .andExpect(jsonPath("$.hits.length()").value(5));
    }

    @Test
    void limit被夹到100() throws Exception {
        mvc.perform(get("/api/v1/stations/search")
                        .param("q", "站")
                        .param("limit", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hits.length()").value(100));
    }

    @Test
    void 百分号按字面量处理() throws Exception {
        mvc.perform(get("/api/v1/stations/search").param("q", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hits.length()").value(0));
    }

    @Test
    void 中文路径参数可查线路() throws Exception {
        mvc.perform(get("/api/v1/stations/{name}/routes", "汉口火车站"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.station").value("汉口火车站"))
                .andExpect(jsonPath("$.routes.length()").value(4))
                .andExpect(jsonPath("$.routes[*].no", hasItem("10路")));
    }

    @Test
    void 未知站返回404() throws Exception {
        mvc.perform(get("/api/v1/stations/{name}/routes", "这个站名肯定不存在"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
    }

    @Test
    void 空搜索词返回400() throws Exception {
        mvc.perform(get("/api/v1/stations/search").param("q", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }
}
