package com.wuhanbus.pro;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.wuhanbus.pro.config.BatchProperties;

@SpringBootApplication
@MapperScan("com.wuhanbus.pro.mapper")
@EnableConfigurationProperties(BatchProperties.class)
public class BusGraphApplication {

    public static void main(String[] args) {
        SpringApplication.run(BusGraphApplication.class, args);
    }
}
