package com.thefineprint.platform.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Composition root of The Fine Print: wires the modules together and serves the web application and its API. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class FinePrintApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinePrintApplication.class, args);
    }
}
