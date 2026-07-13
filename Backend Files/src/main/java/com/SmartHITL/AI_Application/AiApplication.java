package com.SmartHITL.AI_Application;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * ResolviaAI — Main Application Entry Point
 *
 * @EnableAsync enables asynchronous method execution.
 * EmailService methods are annotated with @Async so emails
 * are sent on a background thread without blocking API responses.
 */
@SpringBootApplication
@EnableAsync
public class AiApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiApplication.class, args);
    }
}