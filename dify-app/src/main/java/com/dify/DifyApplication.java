package com.dify;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.dify.**.mapper")
public class DifyApplication {

    public static void main(String[] args) {
        SpringApplication.run(DifyApplication.class, args);
    }
}
