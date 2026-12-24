package br.com.gestaofinanceira.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class CorsConfig {

    @Bean
    public WebMvcConfigurer corsConfigurer(
            @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        List<String> allowedOrigins = new ArrayList<>(
                List.of("http://localhost:3000", "http://localhost:5173"));
        String frontendOrigin = frontendBaseUrl.trim();
        while (frontendOrigin.endsWith("/")) {
            frontendOrigin = frontendOrigin.substring(0, frontendOrigin.length() - 1);
        }
        if (!frontendOrigin.isBlank() && !allowedOrigins.contains(frontendOrigin)) {
            allowedOrigins.add(frontendOrigin);
        }

        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOrigins(allowedOrigins.toArray(String[]::new))
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        .allowedHeaders("Authorization", "Content-Type")
                        .exposedHeaders("Authorization");
            }
        };
    }
}
