package com.research.aiagent.repository;

import com.research.aiagent.model.TrendAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import javax.swing.text.html.Option;
import java.util.Optional;

public interface TrendAnalysisRepository extends JpaRepository<TrendAnalysis, Long> {

    Optional<TrendAnalysis> findTopByOrderByAnalyzedAtDesc();

}
