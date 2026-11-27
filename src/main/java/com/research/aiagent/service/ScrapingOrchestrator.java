package com.research.aiagent.service;

import com.research.aiagent.model.Platform;
import com.research.aiagent.model.ScrapedPost;
import com.research.aiagent.repository.ScrapedPostRepository;
import com.research.aiagent.scraper.PlatformScraper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScrapingOrchestrator {

    private final List<PlatformScraper> scrapers;
    private final ScrapedPostRepository postRepository;

    public Map<Platform, Integer> scrapeAll() {
        final Map<Platform, Integer> results = new EnumMap<>(Platform.class);

        for (final PlatformScraper scraper : scrapers) {
            try {
                final List<ScrapedPost> scrapedPosts = scraper.scrape();
                final List<ScrapedPost> saved = this.postRepository.saveAll(scrapedPosts);
                results.put(scraper.getPlatform(), saved.size());
                log.info("Scraped {} new posts {}", saved.size(), scraper.getPlatform());
            } catch (final Exception ex) {
                log.error("Failed to scrape {}", scraper.getPlatform(), ex.getMessage());
                results.put(scraper.getPlatform(), 0);
            }
        }
        return results;
    }

    public List<ScrapedPost> scrapePlatform(final Platform platform) {
        return this.scrapers.stream()
                .filter(scraper -> scraper.getPlatform() == platform)
                .findFirst()
                .map(PlatformScraper::scrape)
                .map(this.postRepository::saveAll)
                .orElse(List.of());
    }

}
