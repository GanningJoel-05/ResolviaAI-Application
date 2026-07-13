package com.SmartHITL.AI_Application.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig {

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {

            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOriginPatterns(
                                // Local development
                                "http://127.0.0.1:5500",
                                "http://localhost:5500",
                                // Production: reads from application.properties
                                // Set app.cors-allowed-origin=https://yoursite.com
                                "${app.cors-allowed-origin:http://127.0.0.1:5500}"
                        )
                        .allowedMethods("*")
                        .allowedHeaders("*");
            }
        };
    }

}