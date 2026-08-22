package com.citypulse.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class CityPulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(CityPulseApplication.class, args);
    }
}
