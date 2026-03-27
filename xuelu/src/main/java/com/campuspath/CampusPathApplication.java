package com.campuspath;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.campuspath.mapper")
public class CampusPathApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusPathApplication.class, args);
    }
}
