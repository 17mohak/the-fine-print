package com.thefineprint.lab.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Evidence Integrity Lab application: runs the in-house algorithms server-side behind {@code /algo/*} and serves
 * a browser UI from {@code static/}. It holds no state between requests, has no database, makes no outbound
 * calls, and accepts synthetic input only.
 */
@SpringBootApplication
public class LabApplication {

    public static void main(String[] args) {
        SpringApplication.run(LabApplication.class, args);
    }
}
