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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.aziz0519.aiagent.dto.PageResponse;
import com.aziz0519.aiagent.model.Platform;
import com.aziz0519.aiagent.query.Since;
import com.aziz0519.aiagent.service.PostService;

@WebMvcTest(PostController.class)
class PostControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean PostService postService;

    @Test
    void defaultsToFirstPageOfTwentyByScrapedAt() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/posts"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(20));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(isNull(), eq(Since.ALL), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.DESC, "scrapedAt"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void parsesFiltersAndSorts() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/posts")
                .param("platform", "hackernews")
                .param("since", "7d")
                .param("sort", "score")
                .param("direction", "asc")
                .param("size", "10"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(eq(Platform.HACKERNEWS), eq(Since.LAST_7_DAYS), captor.capture());
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.ASC, "score"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void parsesPageAndPostedAtSort() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 3, 5, 0, 0));

        mockMvc.perform(get("/api/posts")
                .param("page", "3")
                .param("size", "5")
                .param("sort", "postedAt"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(isNull(), eq(Since.ALL), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(3);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
        assertThat(captor.getValue().getSort()).containsExactly(
            new Sort.Order(Sort.Direction.DESC, "postedAt"),
            new Sort.Order(Sort.Direction.DESC, "id"));
    }

    @Test
    void clampsOversizedPageSize() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 100, 0, 0));

        mockMvc.perform(get("/api/posts").param("size", "500"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(any(), any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void clampsZeroPageSizeToOne() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 0, 1, 0, 0));

        mockMvc.perform(get("/api/posts").param("size", "0"))
            .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(postService).listPosts(any(), any(), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(1);
    }

    @Test
    void pagePastTheEndIsStillOk() throws Exception {
        when(postService.listPosts(any(), any(), any()))
            .thenReturn(new PageResponse<>(List.of(), 9, 20, 1, 1));

        mockMvc.perform(get("/api/posts").param("page", "9"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void invalidPlatformReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("platform", "foo"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Invalid value 'foo' for parameter 'platform'"))
            .andExpect(jsonPath("$.path").value("/api/posts"));
    }

    @Test
    void invalidSinceReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("since", "yesterday"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'yesterday' for parameter 'since'"));
    }

    @Test
    void invalidPostSortReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("sort", "nope"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'nope' for parameter 'sort'"));
    }

    @Test
    void invalidDirectionReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("direction", "sideways"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'sideways' for parameter 'direction'"));
    }

    @Test
    void negativePageReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("page", "-1"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Parameter 'page' must be greater than or equal to 0"));
    }

    @Test
    void nonNumericPageReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("page", "abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'page'"));
    }

    @Test
    void nonNumericSizeReturnsNamedBadRequest() throws Exception {
        mockMvc.perform(get("/api/posts").param("size", "abc"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'size'"));
    }
}
