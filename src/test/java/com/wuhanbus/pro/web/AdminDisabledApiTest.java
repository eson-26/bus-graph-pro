package com.wuhanbus.pro.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** 没配 ADMIN_TOKEN 时，重导入接口默认不暴露。 */
@SpringBootTest(properties = "app.admin.token=")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminDisabledApiTest extends ApiTestSupport {

    @Test
    void token未配置时接口404() throws Exception {
        mvc.perform(post("/api/v1/admin/reimport").header("X-Admin-Token", "anything"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
