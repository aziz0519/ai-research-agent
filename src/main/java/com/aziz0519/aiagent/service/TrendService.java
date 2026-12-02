package com.aziz0519.aiagent.service;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.mapper.TrendMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.TrendTopic;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.repository.TrendTopicRepository;
import com.aziz0519.aiagent.repository.ScrapedPostRepository;
import com.aziz0519.aiagent.repository.TrendAnalysisRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;

@Service
public class TrendService {

    private final TrendTopicRepository trendTopicRepository;
    private final ScrapedPostRepository scrapedPostRepository;
    private final TrendAnalysisRepository trendAnalysisRepository;
    private final Clock clock;

    public TrendService(TrendTopicRepository trendTopicRepository, ScrapedPostRepository scrapedPostRepository, TrendAnalysisRepository trendAnalysisRepository, Clock clock) {
        this.trendTopicRepository = trendTopicRepository;
        this.scrapedPostRepository = scrapedPostRepository;
        this.trendAnalysisRepository = trendAnalysisRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<TrendSummary> searchTrends(Platform platform, String category, Since since, Pageable pageable) {
        LocalDateTime detectedAfter = since.cutoff(clock);
        Page<TrendTopic> page = trendTopicRepository.search(platform, category, detectedAfter, pageable);
        return PageResponse.from(page.map(TrendMapper::toSummary));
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

    // Keep the old methods for backward compatibility (but they're not used by the new controller)
    public List<TrendTopic> getLatestTrends() {
        final LocalDateTime since = LocalDateTime.now().minusHours(24);
        return this.trendTopicRepository.findByDetectedAtAfterOrderByTrendScoreDesc(since);
    }

    public List<TrendTopic> getTopTrends() {
        return this.trendTopicRepository.findTop20ByOrderByTrendScoreDesc();
    }

    public List<TrendTopic> getTrendsByCategory(final String category) {
        return this.trendTopicRepository.findByCategoryOrderByTrendScoreDesc(category);
    }

    public List<TrendTopic> getTrendsByPlatform(final String platform) {
        return this.trendTopicRepository.findByPrimaryPlatformOrderByTrendScoreDesc(platform);
    }
}
