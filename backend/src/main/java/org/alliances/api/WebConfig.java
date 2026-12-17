package org.alliances.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Value("${app.cors.origins:http://127.0.0.1:5500,http://localhost:5500}") String origins;
    @Override public void addCorsMappings(CorsRegistry registry){
        registry.addMapping("/api/**").allowedOrigins(origins.split(",")).allowedMethods("GET","POST","PATCH","DELETE","OPTIONS").allowedHeaders("Authorization","Content-Type");
    }
}
