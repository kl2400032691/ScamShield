package com.scamshield;

import com.scamshield.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Entry point for the ScamShield Spring Boot backend.
 */
@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class ScamShieldApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScamShieldApplication.class, args);
    }
}
