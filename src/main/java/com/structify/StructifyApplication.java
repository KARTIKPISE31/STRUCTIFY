package com.structify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class StructifyApplication {

    public static void main(String[] args) {
        SpringApplication.run(StructifyApplication.class, args);
    }
}
