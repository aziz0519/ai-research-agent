package com.aziz0519.aiagent.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;

class PostMapperTest {

    @Test
    void previewKeepsContentAtTheBoundary() {
        assertThat(PostMapper.preview("a".repeat(279))).hasSize(279);
        assertThat(PostMapper.preview("a".repeat(280))).hasSize(280);
        assertThat(PostMapper.preview("a".repeat(281))).hasSize(280);
    }

    @Test
    void previewKeepsSupplementaryCharacterAtTheBoundary() {
        String boundary = "a".repeat(279) + "🚀";
        assertThat(PostMapper.preview(boundary)).isEqualTo(boundary);
        assertThat(PostMapper.preview(boundary + "b")).isEqualTo(boundary);
    }

    @Test
    void previewIsNullForNullOrBlankContent() {
        assertThat(PostMapper.preview(null)).isNull();
        assertThat(PostMapper.preview("   ")).isNull();
    }

    @Test
    void mapsPostFields() {
        ScrapedPost post = ScrapedPost.builder()
            .id(55L).externalId("1abc23").platform(Platform.REDDIT)
            .title("title").url("https://example.com").author("someone")
            .score(312).commentCount(47).subReddit("programming")
            .content("body")
            .postedAt(LocalDateTime.of(2026, 12, 1, 22, 10))
            .scrapedAt(LocalDateTime.of(2026, 12, 2, 3, 0))
            .build();

        PostSummary summary = PostMapper.toSummary(post);

        assertThat(summary.id()).isEqualTo(55L);
        assertThat(summary.externalId()).isEqualTo("1abc23");
        assertThat(summary.platform()).isEqualTo(Platform.REDDIT);
        assertThat(summary.contentPreview()).isEqualTo("body");
        assertThat(summary.commentCount()).isEqualTo(47);
    }
}