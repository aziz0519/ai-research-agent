package com.aziz0519.aiagent.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.dto.RelatedPost;
import com.aziz0519.aiagent.dto.TrendDetail;
import com.aziz0519.aiagent.dto.TrendSummary;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.service.TrendService;

@WebMvcTest(TrendController.class)
class TrendControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean TrendService trendService;

    @Test
    void defaultsToFirstPageOfTwentySortedByScore() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/trends"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(20));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(isNull(), isNull(), eq(Since.ALL), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.DESC, "trendScore"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void parsesAllFiltersAndSorts() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 2, 10, 0, 0));

        mockMvc.perform(get("/api/trends")
                .param("page", "2")
                .param("size", "10")
                .param("platform", "reddit")
                .param("category", "DevTools")
                .param("since", "24h")
                .param("sort", "mentionCount")
                .param("direction", "asc"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(
            eq(Platform.REDDIT), eq("DevTools"), eq(Since.LAST_24_HOURS), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.ASC, "mentionCount"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void clampsOversizedPageSize() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 100, 0, 0));

        mockMvc.perform(get("/api/trends").param("size", "500"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(any(), any(), any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void clampsZeroPageSizeToOne() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 1, 0, 0));

        mockMvc.perform(get("/api/trends").param("size", "0"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(trendService).searchTrends(any(), any(), any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(1);
    }

    @Test
    void pagePastTheEndIsStillOk() throws Exception {
        when(trendService.searchTrends(any(), any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 9, 20, 1, 1));

        mockMvc.perform(get("/api/trends").param("page", "9"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void invalidPlatformReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("platform", "foo%"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Invalid value 'foo%' for parameter 'platform'"))
            .andExpect(jsonPath("$.path").value("/api/trends"));
    }

    @Test
    void invalidSinceReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("since", "yesterday"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'yesterday' for parameter 'since'"));
    }

    @Test
    void invalidSortReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("sort", "nope"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'nope' for parameter 'sort'"));
    }

    @Test
    void invalidDirectionReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("direction", "sideways"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'sideways' for parameter 'direction'"));
    }

    @Test
    void negativePageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("page", "-1"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Parameter 'page' must be greater than or equal to 0"));
    }

    @Test
    void nonNumericPageReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/trends").param("page", "abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'page'"));
    }

    @Test
    void getTrendDetailReturnsFullDetail() throws Exception {
        TrendDetail detail = new TrendDetail(
            42L, "AI agents", "Summary", "AI", 25, 0.87, 87, Platform.REDDIT,
            LocalDateTime.of(2026, 12, 1, 10, 0),
            "Mention volume doubled across three subreddits in 24 hours.",
            7L,
            List.of(new RelatedPost(
                55L, "post1", Platform.REDDIT, "We replaced manual code review with an agent",
                "https://reddit.com/r/programming/comments/post1", "someone", 312, 47, "programming",
                LocalDateTime.of(2026, 12, 1, 22, 10), LocalDateTime.of(2026, 12, 2, 3, 0))),
            List.of("post3"));

        when(trendService.getTrendDetail(42L)).thenReturn(detail);

        mockMvc.perform(get("/api/trends/42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(42))
            .andExpect(jsonPath("$.topic").value("AI agents"))
            .andExpect(jsonPath("$.reasoning").value("Mention volume doubled across three subreddits in 24 hours."))
            .andExpect(jsonPath("$.analysisId").value(7))
            .andExpect(jsonPath("$.relatedPosts").isArray())
            .andExpect(jsonPath("$.relatedPosts[0].externalId").value("post1"))
            .andExpect(jsonPath("$.unresolvedRelatedIds").isArray())
            .andExpect(jsonPath("$.unresolvedRelatedIds[0]").value("post3"));
    }

    @Test
    void getTrendDetailMissingIdReturns404() throws Exception {
        when(trendService.getTrendDetail(999L))
            .thenThrow(new com.aziz0519.aiagent.exception.ResourceNotFoundException("Trend not found with id: 999"));

        mockMvc.perform(get("/api/trends/999"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.error").value("Not Found"))
            .andExpect(jsonPath("$.message").value("Trend not found with id: 999"))
            .andExpect(jsonPath("$.path").value("/api/trends/999"));
    }
}
