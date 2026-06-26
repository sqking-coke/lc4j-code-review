package com.codereview.lc4j;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class Lc4jCodeReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(Lc4jCodeReviewApplication.class, args);
    }
}
