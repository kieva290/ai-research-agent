package com.research.aiagent.scheduler;

import com.research.aiagent.model.ScrapedPost;
import com.research.aiagent.repository.ScrapedPostRepository;
import com.research.aiagent.service.LlmAnalysisService;
import com.research.aiagent.service.ScrapingOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ResearchScheduler {

    private final ScrapingOrchestrator scrapingOrchestrator;
    private final ScrapedPostRepository postRepository;
    private final LlmAnalysisService analysisService;

    @Scheduled(cron = "${scraping.cron}")
    public void runResearchCycle() {

        log.info("==== Research cycle started ====");

        // below method would have been used, but requires subscription to Reddit Api, at a cost,
        // final Map<Platform, Integer> results = this.scrapingOrchestrator.scrapeAll();

//        log.info("Scraping completed, Results: {}", results);

        final LocalDateTime since = LocalDateTime.now().minusHours(6);

        final List<ScrapedPost> recentPosts = this.postRepository.findAllScrapedAtAfterByOrderByScoreDesc(since);

        log.info("Scraping completed, Results: {}", recentPosts);

        // we send recentPosts to DeepSeek AI LLM model for analysis, Ollama
        if (!recentPosts.isEmpty()) {
            this.analysisService.analyze(recentPosts);
            log.info("LLM analysis completed for {} posts", recentPosts.size());
        }

        log.info("===== Research cycle completed ====");

    }

}
