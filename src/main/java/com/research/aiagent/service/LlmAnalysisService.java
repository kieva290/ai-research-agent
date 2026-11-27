package com.research.aiagent.service;

import com.research.aiagent.model.Platform;
import com.research.aiagent.model.ScrapedPost;
import com.research.aiagent.model.TrendAnalysis;
import com.research.aiagent.model.TrendTopic;
import com.research.aiagent.repository.TrendAnalysisRepository;
import com.research.aiagent.repository.TrendTopicRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

@Service
@RequiredArgsConstructor
@Slf4j
public class LlmAnalysisService {

    @Value("classpath:prompts/systemDataPrompt.st")
    private Resource systemPrompt;

    private final TrendAnalysisRepository analysisRepository;
    private final TrendTopicRepository topicRepository;
    private final ObjectMapper objectMapper;
    private final ChatAIService chatAIService;

    @Autowired
    @Qualifier("ollamaChatClientBuilder")
    ChatClient.Builder ollamaBuilder;

    /**
     * Sends request to the LLM, and we get response from the LLM,
     * save the rsponse to the trend_analysis
     * @param recentPosts
     * @return
     */
    public TrendAnalysis analyze(final List<ScrapedPost> recentPosts) {
        
        final String trendingPrompt = buildPrompt(recentPosts);
        String rawResponse = null;

        // we try 3-times to communicate with deepseek, llm
        for (int attempt = 1; attempt <= 3; attempt++) {

            try {
                SystemMessage systemMessage = new SystemMessage(systemPrompt.getContentAsString(UTF_8));
                UserMessage userMessage = new UserMessage(trendingPrompt);
                Prompt prompt = new Prompt(List.of(systemMessage, userMessage));

                rawResponse = this.chatAIService.askToDeepSeekAIWithStream(ollamaBuilder, prompt);

                break;
            } catch(final Exception ex) {
                log.warn("DeepSeek attempt {}/3 failed: {}", attempt, ex.getMessage());
                if (attempt < 3) {
                    try {
                        Thread.sleep(2000);
                    } catch (final InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }

        if (rawResponse == null) {
            log.error("All Deepseek attempts failed to respond!");
            rawResponse = "{}";
        }

        TrendAnalysis analysis = TrendAnalysis.builder()
                .rawAnalysis(rawResponse)
                .postsAnalyis(recentPosts.size())
                .build();

        analysis = this.analysisRepository.save(analysis);

        final List<TrendTopic> topics = parseTopics(rawResponse, analysis);
        this.topicRepository.saveAll(topics);
        log.info("Saved {} trend topics from analysis of {} posts.", topics.size(), recentPosts.size());
        
        return analysis;

    }

    private String buildPrompt(List<ScrapedPost> recentPosts) {
        final StringBuilder prompt = new StringBuilder("Here are the latest posts from tech communities:\n\n");
        for (final ScrapedPost post : recentPosts) {
            prompt.append(String.format("[%s] (score: %d, comments: %d) %s%n)",
                    post.getPlatform(),
                    post.getScore(),
                    post.getCommentCount(),
                    post.getTitle()
            ));

            if (post.getContent() !=null && !post.getContent().isBlank()) {

                final String snippet = post.getContent().length() > 200
                        ? post.getContent().substring(0, 200) + "..."
                        : post.getContent();
                prompt.append(" > ").append(snippet).append("\n");

            }
            prompt.append("\n");
        }
        log.info("<<<< buildPrompt input sent to LLM >>>> " + prompt);
        return prompt.toString();

    }

    private List<TrendTopic> parseTopics(String rawResponse, TrendAnalysis analysis) {
        final List<TrendTopic> topics = new ArrayList<>();
        try {
            final JsonNode root = this.objectMapper.readTree(rawResponse);

            final JsonNode contentArray = root.path("content");

            if (!contentArray.isArray() || contentArray.isEmpty()) {
                log.error("Unexpected DeekSeek response structure: {}", rawResponse);
                return topics;
            }

            String content = contentArray.get(0).path("text").asText("").strip();

            if (content.startsWith("```")) {
                content = content.replaceFirst("^```[a-zA-Z]*\\n", "");
                content = content.replaceFirst("^```$\\n", "").strip();
            }

            final JsonNode trendsArray = this.objectMapper.readTree(content);

            if (!trendsArray.isArray()) {
                return topics;
            }

            for (final JsonNode trend : trendsArray) {

                try {
                    final Platform platform = parsePlatform(trend.path("primaryPlatform").asText(""));
                    final List<String> relatedIds = new ArrayList<>();
                    final JsonNode relatedNode = trend.path("relatedPostIds");

                    if (relatedNode.isArray()) {
                        for (final JsonNode id : relatedNode) {
                            relatedIds.add(id.asText());
                        }
                    }

                    final TrendTopic topic = TrendTopic.builder()
                            .topic(trend.path("topic").asText(""))
                            .summary(trend.path("summary").asText(""))
                            .reasoning(trend.path("reasoning").asText(""))
                            .mentionCount(trend.path("mentionCount").asInt(0))
                            .trendScore(trend.path("trendScore").asDouble(0.0))
                            .primaryPlatform(platform)
                            .samplePostIds(String.join(",", relatedIds))
                            .analysis(analysis)
                            .build();

                    topics.add(topic);

                } catch (final Exception ex) {
                    log.error("Failed to parse trend topic: {}", trend, ex);
                }
            }
        } catch (final Exception exe) {
            log.error("Failed to parse Deepseek response: {}", rawResponse, exe);
        }

        return topics;

    }

    private Platform parsePlatform(String primaryPlatform) {
        try {
            return Platform.valueOf(primaryPlatform.toUpperCase());
        } catch (final Exception ex) {
            return null;
        }
    }

}
