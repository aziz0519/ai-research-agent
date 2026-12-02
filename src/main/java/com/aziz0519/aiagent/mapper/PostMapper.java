package com.aziz0519.aiagent.mapper;

import java.time.LocalDateTime;

import com.aziz0519.aiagent.dto.PostSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.ScrapedPost;

public final class PostMapper {

    private PostMapper() {}

    public static PostSummary toSummary(ScrapedPost post) {
        return new PostSummary(
            post.getId(),
            post.getPlatform(),
            post.getExternalId(),
            post.getTitle(),
            post.getUrl(),
            post.getAuthor(),
            post.getScore(),
            post.getCommentCount(),
            post.getSubReddit(),
            preview(post.getContent()),
            post.getPostedAt(),
            post.getScrapedAt()
        );
    }

    public static String preview(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        if (content.codePointCount(0, content.length()) <= 280) {
            return content;
        }
        return content.substring(0, content.offsetByCodePoints(0, 280));
    }
}