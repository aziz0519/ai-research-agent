package com.aziz0519.aiagent.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.aziz0519.aiagent.dto.TrendDetail;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;

class TrendMapperTest {

    @Test
    void signalPercentRoundsAndClamps() {
        assertThat(TrendMapper.signalPercent(0.924)).isEqualTo(92);
        assertThat(TrendMapper.signalPercent(-0.5)).isZero();
        assertThat(TrendMapper.signalPercent(1.5)).isEqualTo(100);
    }

    @Test
    void mapsTrendSummaryWithNullablePlatform() {
        TrendTopic topic = TrendTopic.builder()
            .id(12L)
            .topic("AI code review tools")
            .summary("Teams are adopting agents that review pull requests.")
            .category("DevTools")
            .mentionCount(14)
            .trendScore(0.92)
            .primaryPlatform(null)
            .detectedAt(LocalDateTime.of(2026, 12, 2, 6, 0))
            .build();

        TrendSummary summary = TrendMapper.toSummary(topic);

        assertThat(summary.id()).isEqualTo(12L);
        assertThat(summary.signalPercent()).isEqualTo(92);
        assertThat(summary.primaryPlatform()).isNull();
        assertThat(summary.detectedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 6, 0));
    }

    @Test
    void mapsRelatedPostFields() {
        ScrapedPost post = ScrapedPost.builder()
            .id(55L)
            .externalId("1abc23")
            .platform(Platform.REDDIT)
            .title("We replaced manual code review with an agent")
            .url("https://reddit.com/r/programming/comments/1abc23")
            .author("someone")
            .score(312)
            .commentCount(47)
            .subReddit("programming")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 10))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();

        var related = TrendMapper.toRelatedPost(post);

        assertThat(related.id()).isEqualTo(55L);
        assertThat(related.externalId()).isEqualTo("1abc23");
        assertThat(related.platform()).isEqualTo(Platform.REDDIT);
        assertThat(related.commentCount()).isEqualTo(47);
        assertThat(related.subReddit()).isEqualTo("programming");
    }

    @Test
    void detailIncludesReasoningAndAnalysisIdOrNull() {
        TrendTopic withAnalysis = TrendTopic.builder()
            .id(12L)
            .topic("topic")
            .reasoning("why")
            .analysis(TrendAnalysis.builder().id(7L).build())
            .build();

        TrendDetail detail = TrendMapper.toDetail(withAnalysis, List.of(), List.of("missing"));

        assertThat(detail.reasoning()).isEqualTo("why");
        assertThat(detail.analysisId()).isEqualTo(7L);
        assertThat(detail.unresolvedRelatedIds()).containsExactly("missing");

        TrendTopic withoutAnalysis = TrendTopic.builder().id(13L).topic("topic").build();

        assertThat(TrendMapper.toDetail(withoutAnalysis, List.of(), List.of()).analysisId()).isNull();
    }
}