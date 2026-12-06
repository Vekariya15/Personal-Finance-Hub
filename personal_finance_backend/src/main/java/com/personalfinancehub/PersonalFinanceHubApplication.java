package com.personalfinancehub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class PersonalFinanceHubApplication {

    public static void main(String[] args) {

        SpringApplication.run(
                PersonalFinanceHubApplication.class,
                args
        );
    }
}