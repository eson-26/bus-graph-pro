package com.wuhanbus.pro.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminApiTest extends ApiTestSupport {

    @Test
    void 正确token导入后版本递增() throws Exception {
        mvc.perform(get("/api/v1/meta/stats"))
                .andExpect(jsonPath("$.graphVersion").value(1));

        mvc.perform(post("/api/v1/admin/reimport").header("X-Admin-Token", "test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.routes").value(65))
                .andExpect(jsonPath("$.stations").value(923))
                .andExpect(jsonPath("$.graphVersion").value(2));

        mvc.perform(get("/api/v1/meta/stats"))
                .andExpect(jsonPath("$.graphVersion").value(2));
    }

    @Test
    void token错误返回403() throws Exception {
        mvc.perform(post("/api/v1/admin/reimport").header("X-Admin-Token", "wrong"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 无token返回403() throws Exception {
        mvc.perform(post("/api/v1/admin/reimport"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
