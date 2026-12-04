package com.aziz0519.aiagent.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.model.Platform;

import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TrendTopicRepository extends JpaRepository<TrendTopic, Long> {

    @Query("""
           SELECT t FROM TrendTopic t
           WHERE (:platform IS NULL OR t.primaryPlatform = :platform)
           AND (:category IS NULL OR t.category = :category)
           AND (cast(:detectedAfter as LocalDateTime) IS NULL OR t.detectedAt >= :detectedAfter)
           """)
    Page<TrendTopic> search(
        Platform platform,
        String category,
        @Param("detectedAfter") LocalDateTime detectedAfter,
        Pageable pageable
    );

    long countByDetectedAtAfter(LocalDateTime detectedAt);

    List<TrendTopic> findByDetectedAtAfterOrderByTrendScoreDesc(LocalDateTime since);

    List<TrendTopic> findTop20ByOrderByTrendScoreDesc();

    List<TrendTopic> findByCategoryOrderByTrendScoreDesc(String category);

    List<TrendTopic> findByPrimaryPlatformOrderByTrendScoreDesc(String platform);
}
