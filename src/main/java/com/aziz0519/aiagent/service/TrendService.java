package com.aziz0519.aiagent.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.repository.TrendTopicRepository;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.model.Platform;

@Service
@RequiredArgsConstructor
public class TrendService {

    private final TrendTopicRepository trendTopicRepository;
    private final ScrapedPostRepository scrapedPostRepository;
    private final TrendAnalysisRepository trendAnalysisRepository;
    private final Clock clock;

    public List<TrendTopic> getLatestTrends() {
        final LocalDateTime since = LocalDateTime.now().minusHours(24);
        return this.trendTopicRepository.findByDetectedAtAfterOrderByTrendScoreDesc(since);
    }

    public List<TrendTopic> getTopTrends() {
        return this.trendTopicRepository.findTop20ByOrderByTrendScoreDesc();
            
    }

    public List<TrendTopic> getTrendsByCategory(final String category) {
        // Implement category-based retrieval logic
        return this.trendTopicRepository.findByCategoryOrderByTrendScoreDesc(category);
    }

    public List<TrendTopic> getTrendsByPlatform(final String platform) {
        // Implement platform-based retrieval logic
        return this.trendTopicRepository.findByPrimaryPlatformOrderByTrendScoreDesc(platform);
    }
    
    @Transactional(readOnly = true)
    public StatsResponse getStats() {
        Map<Platform, Long> postsByPlatform = new EnumMap<>(Platform.class);
        for (Platform platform : Platform.values()) {
            postsByPlatform.put(platform, this.scrapedPostRepository.countByPlatform(platform));
        }

        Map<Platform, LocalDateTime> lastScrapedAtByPlatform = new EnumMap<>(Platform.class);
        for (ScrapedPostRepository.PlatformLastScraped row : this.scrapedPostRepository.findLastScrapedAtByPlatform()) {
            lastScrapedAtByPlatform.put(row.getPlatform(), row.getLastScrapedAt());
        }

        LocalDateTime cutoff = LocalDateTime.now(this.clock).minusHours(24);
        long activeTrends = this.trendTopicRepository.countByDetectedAtAfter(cutoff);

        LocalDateTime lastAnalysisAt = this.trendAnalysisRepository.findTopByOrderByAnalyzedAtDesc()
            .map(com.aziz0519.aiagent.model.TrendAnalysis::getAnalyzedAt)
            .orElse(null);

        return new StatsResponse(
            this.scrapedPostRepository.count(),
            postsByPlatform,
            activeTrends,
            this.trendTopicRepository.count(),
            lastAnalysisAt,
            lastScrapedAtByPlatform
        );
    }

}
