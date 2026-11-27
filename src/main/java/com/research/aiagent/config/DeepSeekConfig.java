package com.research.aiagent.config;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
@RequiredArgsConstructor
public class DeepSeekConfig {
//
//    private final ChatClient.Builder chatClient;
//
//    @Value("$spring.ai.deepseek.api-key")
//    private String apiKey;
//
//    @Bean
//    public ChatClient deepSeekChatClient() {
//        return this.chatClient
//                .build();
//    }

}
