package com.research.aiagent.repository;

import com.research.aiagent.model.TrendTopic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TrendTopicRepository extends JpaRepository<TrendTopic, Long> {

    List<TrendTopic> findByDetectedAtAfterOrderByTrendScoreDesc(LocalDateTime since);

    List<TrendTopic> findTop20ByOrderByTrendScoreDesc();

    List<TrendTopic> findByCategoryOrderByTrendScoreDesc(String category);

    List<TrendTopic> findByPrimaryPlatformOrderByTrendScoreDesc(String platform);

}
