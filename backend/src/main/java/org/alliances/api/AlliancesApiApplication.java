package org.alliances.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AlliancesApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(AlliancesApiApplication.class, args);
    }
}
