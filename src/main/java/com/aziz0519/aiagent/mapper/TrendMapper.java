package com.aziz0519.aiagent.mapper;

import java.time.LocalDateTime;
import java.util.List;

import com.aziz0519.aiagent.dto.RelatedPost;
import com.aziz0519.aiagent.dto.TrendDetail;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendTopic;

public final class TrendMapper {

    private TrendMapper() {}

    public static TrendSummary toSummary(TrendTopic topic) {
        return new TrendSummary(
            topic.getId(),
            topic.getTopic(),
            topic.getSummary(),
            topic.getCategory(),
            topic.getMentionCount(),
            topic.getTrendScore(),
            signalPercent(topic.getTrendScore()),
            topic.getPrimaryPlatform(),
            topic.getDetectedAt()
        );
    }

    public static TrendDetail toDetail(
        TrendTopic topic,
        List<RelatedPost> relatedPosts,
        List<String> unresolvedRelatedIds
    ) {
        Long analysisId = null;
        if (topic.getAnalysis() != null) {
            analysisId = topic.getAnalysis().getId();
        }
        return new TrendDetail(
            topic.getId(),
            topic.getTopic(),
            topic.getSummary(),
            topic.getCategory(),
            topic.getMentionCount(),
            topic.getTrendScore(),
            signalPercent(topic.getTrendScore()),
            topic.getPrimaryPlatform(),
            topic.getDetectedAt(),
            topic.getReasoning(),
            analysisId,
            relatedPosts,
            unresolvedRelatedIds
        );
    }

    public static RelatedPost toRelatedPost(ScrapedPost post) {
        return new RelatedPost(
            post.getId(),
            post.getExternalId(),
            post.getPlatform(),
            post.getTitle(),
            post.getUrl(),
            post.getAuthor(),
            post.getScore(),
            post.getCommentCount(),
            post.getSubReddit(),
            post.getPostedAt(),
            post.getScrapedAt()
        );
    }

    public static int signalPercent(double score) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, score)) * 100);
    }
}