package com.aziz0519.aiagent.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.aziz0519.aiagent.model.ScrapedPost;

import com.aziz0519.aiagent.model.Platform;

import java.util.Collection;
import java.util.List;
import java.time.LocalDateTime;

public interface ScrapedPostRepository extends JpaRepository<ScrapedPost, Long> {

    boolean existsByExternalIdAndPlatform(String externalId, Platform platform);

    long countByPlatform(Platform platform);

    @Query("""
        select p.platform as platform, max(p.scrapedAt) as lastScrapedAt
        from ScrapedPost p
        group by p.platform
        """)
    List<PlatformLastScraped> findLastScrapedAtByPlatform();

    interface PlatformLastScraped {

        Platform getPlatform();

        LocalDateTime getLastScrapedAt();
    }

    List<ScrapedPost> findAllByScrapedAtGreaterThanEqualOrderByScoreDesc(LocalDateTime scrapedAt);

    @Query("""
        select p from ScrapedPost p
        where (:platform is null or p.platform = :platform)
          and (cast(:scrapedAfter as LocalDateTime) is null or p.scrapedAt >= :scrapedAfter)
        """)
    Page<ScrapedPost> search(
        @Param("platform") Platform platform,
        @Param("scrapedAfter") LocalDateTime scrapedAfter,
        Pageable pageable);

    List<ScrapedPost> findByExternalIdIn(Collection<String> externalIds);
}
