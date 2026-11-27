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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class LlmAnalysisService {

    private static final String SYSTEM_PROMPT = """
            You are an AI research analyst specializing in technology trends and startup ideas.
            
            You will receive a batch of posts from Reddit, Hacker News, and Product Hunt.
            
            Analyze them and identify the top emerging trends, recurring topics, and notable signals.
            
            For each trend you identify, respond with ONLY a JSON array (no markdown, no preamble)
            
            [
                {
                    "topic": "Short topic name",
                    "summary": "2-3 sentence summary of the trend",
                    "reasoning": "Why this is significant and why it's trendnding now",
                    "category": "One of: AI/ML, DevTools, SaaS, Infrastructure, Security, Web3, Hardware, Other",
                    "mentionCount": 5,
                    "trendScore": 0.85,
                    "primaryPlatform": "REDDIT",
                    "relatedPostIds": ["ext_id_1, "ext_id_2""]
                }
            ]
            
            Rules:
            - Identify 5-10 trends maximum
            - trendScore is 0.0 to 1.0 (1.0 = extremely strong signal)
            - mentionCount = how many posts in this batch relate to this trend
            - Only include trends mentioned in 2+ posts OR with very high engagement (score > 200)
            - Focus on EMERGING trends, not well-established topics
            - primaryPlatform = where the trend is strongest
            """;

//    private final ChatClient deepSeekWebClient;
    private final TrendAnalysisRepository analysisRepository;
    private final TrendTopicRepository topicRepository;
    private final ObjectMapper objectMapper;
    private final ChatAIService chatAIService;

    @Autowired
    @Qualifier("ollamaChatClientBuilder")
    ChatClient.Builder ollamaBuilder;

    @Value("${spring.ai.ollama.chat.model}")
    private String model;

    /**
     * Sends request to the LLM, and we get response from the LLM,
     * save the rsponse to the trend_analysis
     * @param recentPosts
     * @return
     */
    public TrendAnalysis analyze(final List<ScrapedPost> recentPosts) {
        
        final String userPrompt = buildPrompt(recentPosts);
        String rawResponse = null;

        // we try 3-times to communicate with deepseek, llm
        for (int attempt = 1; attempt <= 3; attempt++) {

            try {
                // DeepSeek Message API: system in a top-level field, not inside messages
                final Map<String, Object> requestBody = Map.of(
                        "max_tokens", 4000,
                        "system", SYSTEM_PROMPT,
                        "messages", List.of(Map.of("role", "user", "content", userPrompt))
                );

//                rawResponse = this.deepSeekWebClient.post()
//                        .uri("/v1")
//                        .bodyValue(requestBody)
//                        .retrieve()
//                        .bodyToMono(String.class)
//                        .block();

                rawResponse = this.chatAIService.askToDeepSeekAIWithStream(ollamaBuilder, SYSTEM_PROMPT, requestBody);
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

        return prompt.toString();

    }

    private List<TrendTopic> parseTopics(String rawResponse, TrendAnalysis analysis) {
        final List<TrendTopic> topics = new ArrayList<>();
        try {
            final JsonNode root = this.objectMapper.readTree(rawResponse);

            final JsonNode contentArray = root.path("content");

            if (!contentArray.isArray() || contentArray.isEmpty()) {
                log.error("Unexpected Deekseek response structure: {}", rawResponse);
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
