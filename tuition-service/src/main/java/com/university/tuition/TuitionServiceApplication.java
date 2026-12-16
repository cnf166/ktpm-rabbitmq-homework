package com.university.tuition;

import com.university.tuition.config.TuitionProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(TuitionProperties.class)
public class TuitionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TuitionServiceApplication.class, args);
    }
}
