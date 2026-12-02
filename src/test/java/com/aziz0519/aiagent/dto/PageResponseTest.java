package com.aziz0519.aiagent.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class PageResponseTest {

    @Test
    void mapsPageMetadata() {
        PageResponse<String> response = PageResponse.from(
            new PageImpl<>(List.of("only"), PageRequest.of(1, 2), 5));

        assertThat(response.content()).containsExactly("only");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(5);
        assertThat(response.totalPages()).isEqualTo(3);
    }

    @Test
    void emptyPageHasZeroTotalPages() {
        PageResponse<String> response = PageResponse.from(
            new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }
}