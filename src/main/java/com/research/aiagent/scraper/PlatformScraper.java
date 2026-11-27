package com.research.aiagent.scraper;

import com.research.aiagent.model.Platform;
import com.research.aiagent.model.ScrapedPost;

import java.util.List;

public interface PlatformScraper {

    Platform getPlatform();

    List<ScrapedPost> scrape();

}
