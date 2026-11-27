package com.research.aiagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AiResearchAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiResearchAgentApplication.class, args);
    }

}
