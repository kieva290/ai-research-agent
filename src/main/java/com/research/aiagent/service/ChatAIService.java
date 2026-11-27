package com.research.aiagent.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.chat.client.autoconfigure.ChatClientBuilderConfigurer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ChatAIService {

    @Bean
    @Scope("prototype")
    ChatClient.Builder ollamaChatClientBuilder(ChatClientBuilderConfigurer chatClientBuilderConfigurer,
                                               @Qualifier("ollamaChatModel") ChatModel chatModel) {
        ChatClient.Builder builder = ChatClient.builder(chatModel);
        return chatClientBuilderConfigurer.configure(builder);
    }

    public String askToDeepSeekAIWithStream(ChatClient.Builder chatClient, String prompt, Map<String, Object> requestBody) {
        return chatClient
                .build()
                .prompt()
                .user(u -> u.text(prompt).params(requestBody))
                .call()
                .content();
    }

}
