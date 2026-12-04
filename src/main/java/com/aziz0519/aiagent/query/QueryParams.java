package com.aziz0519.aiagent.query;

import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.exception.BadRequestException;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Locale;

public final class QueryParams {

    private QueryParams() {}

    public static Platform platform(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Platform.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid value '" + value + "' for parameter 'platform'");
        }
    }

    public static String text(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public static String category(String value) {
        return text(value);
    }

    public static Since since(String value) {
        if (value == null || value.isBlank()) {
            return Since.ALL;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if ("all".equals(trimmed)) {
            return Since.ALL;
        }
        if ("24h".equals(trimmed)) {
            return Since.LAST_24_HOURS;
        }
        if ("7d".equals(trimmed)) {
            return Since.LAST_7_DAYS;
        }
        throw new BadRequestException("Invalid value '" + value + "' for parameter 'since'");
    }

    public static Sort.Direction direction(String value) {
        if (value == null || value.isBlank()) {
            return Sort.Direction.DESC;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if ("asc".equals(trimmed)) {
            return Sort.Direction.ASC;
        }
        if ("desc".equals(trimmed)) {
            return Sort.Direction.DESC;
        }
        throw new BadRequestException("Invalid value '" + value + "' for parameter 'direction'");
    }

    public static TrendSort trendSort(String value) {
        if (value == null || value.isBlank()) {
            return TrendSort.TREND_SCORE;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if ("trendscore".equals(trimmed)) {
            return TrendSort.TREND_SCORE;
        }
        if ("detectedat".equals(trimmed)) {
            return TrendSort.DETECTED_AT;
        }
        if ("mentioncount".equals(trimmed)) {
            return TrendSort.MENTION_COUNT;
        }
        throw new BadRequestException("Invalid value '" + value + "' for parameter 'sort'");
    }

    public static int page(String value) {
        try {
            int page = Integer.parseInt(value);
            if (page < 0) {
                throw new BadRequestException("Parameter 'page' must be greater than or equal to 0");
            }
            return page;
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid value '" + value + "' for parameter 'page'");
        }
    }

    public static int size(String value) {
        try {
            int size = Integer.parseInt(value);
            if (size < 1) {
                return 1;
            }
            if (size > 100) {
                return 100;
            }
            return size;
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid value '" + value + "' for parameter 'size'");
        }
    }

    public static Pageable trendPageable(int page, int size, String sort, String direction) {
        return PageRequest.of(page, size, Sort.by(direction(direction), trendSort(sort).property()).and(Sort.by(Sort.Direction.DESC, "id")));
    }

    public static PostSort postSort(String value) {
        if (value == null || value.isBlank()) {
            return PostSort.SCRAPED_AT;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if ("scrapedat".equals(trimmed)) {
            return PostSort.SCRAPED_AT;
        }
        if ("score".equals(trimmed)) {
            return PostSort.SCORE;
        }
        if ("postedat".equals(trimmed)) {
            return PostSort.POSTED_AT;
        }
        throw new BadRequestException("Invalid value '" + value + "' for parameter 'sort'");
    }

    public static Pageable postPageable(int page, int size, String sort, String direction) {
        return PageRequest.of(page, size, Sort.by(direction(direction), postSort(sort).property()).and(Sort.by(Sort.Direction.DESC, "id")));
    }

    public enum TrendSort {
        TREND_SCORE("trendScore"),
        DETECTED_AT("detectedAt"),
        MENTION_COUNT("mentionCount");

        private final String property;

        TrendSort(String property) {
            this.property = property;
        }

        public String property() {
            return property;
        }
    }

    public enum PostSort {
        SCRAPED_AT("scrapedAt"),
        SCORE("score"),
        POSTED_AT("postedAt");

        private final String property;

        PostSort(String property) {
            this.property = property;
        }

        public String property() {
            return property;
        }
    }
}
