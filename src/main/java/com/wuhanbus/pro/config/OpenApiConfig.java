package com.wuhanbus.pro.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI busOpenApi() {
        return new OpenAPI().info(new Info()
                .title("武汉公交换乘服务")
                .version("1.0.0")
                .description("基于真实线路数据的换乘查询、站点搜索与线路详情"));
    }
}
