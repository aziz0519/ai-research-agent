package com.aziz0519.aiagent.service;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.RelatedPost;
import com.aziz0519.aiagent.dto.StatsResponse;
import com.aziz0519.aiagent.dto.TrendDetail;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.exception.ResourceNotFoundException;
import com.aziz0519.aiagent.mapper.TrendMapper;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    @Transactional(readOnly = true)
    public TrendDetail getTrendDetail(long id) {
        TrendTopic topic = this.trendTopicRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Trend not found with id: " + id));

        List<String> samplePostIds = parseSamplePostIds(topic.getSamplePostIds());
        List<String> uniqueSamplePostIds = deduplicatePreservingOrder(samplePostIds);
        List<RelatedPost> relatedPosts = Collections.emptyList();
        List<String> unresolvedRelatedIds = Collections.emptyList();

        if (!uniqueSamplePostIds.isEmpty()) {
            List<ScrapedPost> posts = this.scrapedPostRepository.findByExternalIdIn(uniqueSamplePostIds);
            Map<String, ScrapedPost> bestMatchByExternalId = resolveBestMatches(posts, topic.getPrimaryPlatform());
            
            relatedPosts = new ArrayList<>();
            unresolvedRelatedIds = new ArrayList<>();
            
            for (String externalId : uniqueSamplePostIds) {
                ScrapedPost matchedPost = bestMatchByExternalId.get(externalId);
                if (matchedPost != null) {
                    relatedPosts.add(TrendMapper.toRelatedPost(matchedPost));
                } else {
                    unresolvedRelatedIds.add(externalId);
                }
            }
        }

        return TrendMapper.toDetail(topic, relatedPosts, unresolvedRelatedIds);
    }

    private List<String> deduplicatePreservingOrder(List<String> ids) {
        Set<String> seen = new HashSet<>();
        List<String> result = new ArrayList<>();
        for (String id : ids) {
            if (seen.add(id)) {
                result.add(id);
            }
        }
        return result;
    }

    private List<String> parseSamplePostIds(String samplePostIds) {
        if (samplePostIds == null || samplePostIds.isBlank()) {
            return Collections.emptyList();
        }
        String[] parts = samplePostIds.split(",");
        List<String> result = new ArrayList<>(parts.length);
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private Map<String, ScrapedPost> resolveBestMatches(List<ScrapedPost> posts, Platform primaryPlatform) {
        Map<String, ScrapedPost> bestByExternalId = new java.util.LinkedHashMap<>();
        for (ScrapedPost post : posts) {
            String externalId = post.getExternalId();
            ScrapedPost currentBest = bestByExternalId.get(externalId);
            if (currentBest == null) {
                bestByExternalId.put(externalId, post);
            } else {
                boolean currentMatchesPrimary = primaryPlatform != null && primaryPlatform.equals(currentBest.getPlatform());
                boolean newMatchesPrimary = primaryPlatform != null && primaryPlatform.equals(post.getPlatform());
                if (newMatchesPrimary && !currentMatchesPrimary) {
                    bestByExternalId.put(externalId, post);
                } else if (newMatchesPrimary == currentMatchesPrimary) {
                    if (post.getScrapedAt().isAfter(currentBest.getScrapedAt())) {
                        bestByExternalId.put(externalId, post);
                    }
                }
            }
        }
        return bestByExternalId;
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
