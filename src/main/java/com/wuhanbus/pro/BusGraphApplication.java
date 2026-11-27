package com.wuhanbus.pro;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.wuhanbus.pro.mapper")
public class BusGraphApplication {

    public static void main(String[] args) {
        SpringApplication.run(BusGraphApplication.class, args);
    }
}
