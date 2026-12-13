package com.dingxirun.kbqa;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.dingxirun.kbqa.mapper")
@SpringBootApplication
public class KbQaApplication {

    public static void main(String[] args) {
        SpringApplication.run(KbQaApplication.class, args);
    }
}
