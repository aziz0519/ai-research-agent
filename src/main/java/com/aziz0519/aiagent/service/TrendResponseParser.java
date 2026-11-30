package com.aziz0519.aiagent.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.model.TrendAnalysis;
import com.aziz0519.aiagent.model.TrendTopic;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class TrendResponseParser {

    private final ObjectMapper objectMapper;

    public TrendResponseParser(final ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<TrendTopic> parse(final String rawResponse, final TrendAnalysis analysis) {
        final JsonNode root = readJson(rawResponse, "OpenAI returned invalid JSON");
        final String content = extractContent(root);
        final JsonNode payload = readJson(stripFences(content), "OpenAI content is not valid JSON");
        final JsonNode trends = payload.isObject() ? payload.path("trends") : payload;

        if (!trends.isArray()) {
            throw new LlmAnalysisException("OpenAI response has no trends array");
        }

        final List<TrendTopic> topics = new ArrayList<>();
        for (final JsonNode node : trends) {
            final TrendTopic topic = toTopic(node, analysis);
            if (topic != null) {
                topics.add(topic);
            }
        }
        return topics;
    }

    private JsonNode readJson(final String value, final String errorMessage) {
        try {
            return this.objectMapper.readTree(value);
        } catch (final JsonProcessingException e) {
            throw new LlmAnalysisException(errorMessage, e);
        }
    }

    private String extractContent(final JsonNode root) {
        if (root.isArray()) {
            return root.toString();
        }
        final JsonNode message = root.path("choices").path(0).path("message");
        final String content = message.path("content").asText(null);
        if (content != null) {
            return content;
        }
        if (root.has("trends")) {
            return root.toString();
        }
        throw new LlmAnalysisException("Unrecognized OpenAI response structure");
    }

    private String stripFences(final String content) {
        return content.replaceFirst("^```[a-zA-Z]*\\s*", "")
            .replaceFirst("```\\s*$", "")
            .trim();
    }

    private TrendTopic toTopic(final JsonNode node, final TrendAnalysis analysis) {
        final String topic = node.path("topic").asText("").trim();
        if (topic.isEmpty()) {
            log.warn("Skipping trend with no topic: {}", node);
            return null;
        }

        final double score = node.path("trendScore").asDouble(Double.NaN);
        final int mentions = node.path("mentionCount").asInt(-1);
        if (Double.isNaN(score) || score < 0.0 || score > 1.0 || mentions < 0) {
            log.warn("Skipping trend with invalid score or mention count: {}", node);
            return null;
        }

        return TrendTopic.builder()
            .topic(topic)
            .summary(node.path("summary").asText(""))
            .reasoning(node.path("reasoning").asText(""))
            .category(node.path("category").asText("Other"))
            .mentionCount(mentions)
            .trendScore(score)
            .primaryPlatform(parsePlatform(node.path("primaryPlatform").asText("")))
            .samplePostIds(String.join(",", relatedPostIds(node)))
            .analysis(analysis)
            .build();
    }

    private List<String> relatedPostIds(final JsonNode node) {
        JsonNode ids = node.path("relatedPostIds");
        if (!ids.isArray()) {
            ids = node.path("relatedpostIds");
        }
        final List<String> result = new ArrayList<>();
        if (ids.isArray()) {
            for (final JsonNode id : ids) {
                result.add(id.asText());
            }
        }
        return result;
    }

    private Platform parsePlatform(final String value) {
        if (value.isBlank()) {
            return null;
        }
        try {
            return Platform.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException e) {
            return null;
        }
    }

}
