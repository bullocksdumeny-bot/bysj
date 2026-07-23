package com.campusworkflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CampusWorkflowApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusWorkflowApplication.class, args);
    }
}
