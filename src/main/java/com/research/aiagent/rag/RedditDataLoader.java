package com.research.aiagent.rag;

import com.research.aiagent.model.Platform;
import com.research.aiagent.model.ScrapedPost;
import com.research.aiagent.repository.ScrapedPostRepository;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class RedditDataLoader {

    private final Resource redditSampleFile;
    private final ObjectMapper objectMapper;
    private final ScrapedPostRepository postRepository;

    public RedditDataLoader(@Value("classpath:data/redditSampleDataset.json") Resource redditSampleFile,
                            ObjectMapper objectMapper,
                            ScrapedPostRepository postRepository) {
        this.redditSampleFile = redditSampleFile;
        this.objectMapper = objectMapper;
        this.postRepository = postRepository;
    }

    @Value("${scraping.reddit.subreddits}")
    private List<String> subreddits;

    @Value("${scraping.reddit.posts-per-subreddit}")
    private int postsPerSubreddit;

    @PostConstruct
    public void loadRedditDataToPostgresDatabase() throws IOException {

        final Map<Platform, Integer> results = new EnumMap<>(Platform.class);

        final List<ScrapedPost> scrapedPosts = new ArrayList<>();

        log.info("Reddit scrapper started");

        for (final String subreddit : this.subreddits) {

            System.out.println("<< subreddit looping >> " + subreddit);

            try (InputStream inputStream = redditSampleFile.getInputStream()) {

                final JsonNode root = this.objectMapper.readTree(inputStream);

                final JsonNode children = root.path("data")
                        .path("children");

                for (final JsonNode data : children) {

                    System.out.println("<< looping thru children >> ");

                   // final JsonNode data = child.path("data");

                    final String externalId = data.path("id")
                            .asText("");

                    System.out.println("<< externalId >> " + externalId);

                    if (externalId.isBlank()) {
                        continue;
                    }

                    if (this.postRepository.existsByPlatformAndExternalId(Platform.REDDIT, externalId)) {
                        continue;
                    }

                    final String title = data.path("title")
                            .asText("");
                    if (title.isBlank()) {
                        continue;
                    }

                    final String selftext = data.path("body")
                            .asString("")
                            .trim();

                    final String content = selftext.isBlank()
                            ? title.substring(0, Math.min(title.length(), 500))
                            : selftext;

                    final String postedAtEpoch = data.path("createdAt").asString().isBlank() ?
                            data.path("commentCreatedAt").asString() : data.path("createdAt").asString();

                    final LocalDateTime postedAt = OffsetDateTime.parse(postedAtEpoch).toLocalDateTime();

                    final String redditUrl = data.path("url").asText(null);
                    final String author = data.path("authorName").asText(null);
                    final int score = data.path("score").asInt(0);
                    final int commentCount = data.path("commentUpVotes").asInt(0);
                    final String subredditName = data.path("subredditName").asText(subreddit);

                    final ScrapedPost post = ScrapedPost.builder()
                            .platform(Platform.REDDIT)
                            .externalId(externalId)
                            .title(title)
                            .content(content)
                            .proxyIpUsed("proxyIp")
                            .url(redditUrl)
                            .author(author)
                            .score(score)
                            .commentCount(commentCount)
                            .subReddit(subredditName)
                            .postedAt(postedAt)
                            .build();

                    scrapedPosts.add(post);
                }

            }

            log.info("Reddit r/{} scraped: {} new posts", subreddit, scrapedPosts.size());

        }

        final List<ScrapedPost> saved = this.postRepository.saveAll(scrapedPosts);

        results.put(Platform.REDDIT, saved.size());

        log.info("Scraped {} new posts {}", saved.size(), Platform.REDDIT);

    }


}
