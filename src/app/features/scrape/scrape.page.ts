import { Component, inject, signal, computed, DestroyRef, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { ApiService } from '../../core/api/api.service';
import { RunCycleService } from '../../shared/run-cycle/run-cycle.service';
import { StatsResponse, PostSummary, PageResponse, Platform, PLATFORMS, PostQuery, Since, PostSort, Direction } from '../../core/api/api.models';
import { PageHeader } from '../../shared/page-header/page-header';
import { PlatformBadge } from '../../shared/platform-badge/platform-badge';
import { EmptyState } from '../../shared/empty-state/empty-state';
import { ErrorState } from '../../shared/error-state/error-state';
import { RunCyclePanel } from '../../shared/run-cycle-panel/run-cycle-panel';
import { RunCycleButton } from '../../shared/run-cycle-button/run-cycle-button';
import { Pagination } from '../../shared/pagination/pagination';
import { formatNumber, formatPlatform, formatRelativeTime, formatDateTime } from '../../core/format/format';

@Component({
  selector: 'app-scrape-page',
  imports: [
    CommonModule,
    PageHeader,
    PlatformBadge,
    EmptyState,
    ErrorState,
    RunCyclePanel,
    RunCycleButton,
    Pagination,
  ],
  templateUrl: './scrape.page.html',
  styleUrl: './scrape.page.css',
  standalone: true,
})
export class ScrapePage implements OnInit {
  private api = inject(ApiService);
  private destroyRef = inject(DestroyRef);
  protected runCycle = inject(RunCycleService);

  protected stats = signal<StatsResponse | null>(null);
  protected posts = signal<PostSummary[]>([]);
  protected statsLoading = signal(false);
  protected postsLoading = signal(false);
  protected statsError = signal<string | null>(null);
  protected statsErrorStatus = signal<number | null>(null);
  protected postsError = signal<string | null>(null);
  protected postsErrorStatus = signal<number | null>(null);
  protected lastUpdated = signal<Date | null>(null);

  protected page = signal(0);
  protected size = signal(20);
  protected totalElements = signal(0);
  protected totalPages = signal(0);

  protected platformFilter = signal<Platform | null>(null);
  protected sinceFilter = signal<Since>('all');
  protected sortFilter = signal<PostSort>('scrapedAt');
  protected directionFilter = signal<Direction>('desc');

  private statsRequestId = 0;
  private postsRequestId = 0;

  ngOnInit(): void {
    this.loadStats();
    this.loadPosts();
    this.runCycle.completed.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.refresh();
    });
  }

  protected refresh(): void {
    this.loadStats();
    this.loadPosts();
  }

  protected loadStats(): void {
    this.statsLoading.set(true);
    this.statsError.set(null);
    const requestId = ++this.statsRequestId;

    this.api.getStats().subscribe({
      next: (data) => {
        if (requestId !== this.statsRequestId) return;
        this.stats.set(data);
        this.statsLoading.set(false);
        this.lastUpdated.set(new Date());
      },
      error: (err) => {
        if (requestId !== this.statsRequestId) return;
        this.statsError.set(err.message);
        this.statsErrorStatus.set(err.status ?? null);
        this.statsLoading.set(false);
      },
    });
  }

  protected loadPosts(): void {
    this.postsLoading.set(true);
    this.postsError.set(null);
    const requestId = ++this.postsRequestId;

    const query: PostQuery = {
      page: this.page(),
      size: this.size(),
      platform: this.platformFilter() ?? undefined,
      since: this.sinceFilter() ?? undefined,
      sort: this.sortFilter(),
      direction: this.directionFilter(),
    };

    this.api.getPosts(query).subscribe({
      next: (data) => {
        if (requestId !== this.postsRequestId) return;
        this.posts.set(data.content);
        this.totalElements.set(data.totalElements);
        this.totalPages.set(data.totalPages);
        this.postsLoading.set(false);
        this.lastUpdated.set(new Date());
      },
      error: (err) => {
        if (requestId !== this.postsRequestId) return;
        this.posts.set([]);
        this.totalElements.set(0);
        this.totalPages.set(0);
        this.postsError.set(err.message);
        this.postsErrorStatus.set(err.status ?? null);
        this.postsLoading.set(false);
      },
    });
  }

  protected onPageChange(newPage: number): void {
    if (newPage !== this.page()) {
      this.page.set(newPage);
      this.loadPosts();
    }
  }

  protected onFilterChange(): void {
    this.page.set(0);
    this.loadPosts();
  }

  protected onPlatformChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.platformFilter.set((value || null) as Platform | null);
    this.onFilterChange();
  }

  protected onSinceChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value as Since;
    this.sinceFilter.set(value);
    this.onFilterChange();
  }

  protected onSortChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value as PostSort;
    this.sortFilter.set(value);
    this.onFilterChange();
  }

  protected onDirectionChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value as Direction;
    this.directionFilter.set(value);
    this.onFilterChange();
  }

  protected platformRows = computed(() => {
    const stats = this.stats();
    if (!stats) return [];

    const total = stats.totalPosts;
    return PLATFORMS.map((platform) => ({
      platform,
      count: stats.postsByPlatform?.[platform] ?? 0,
      lastScraped: stats.lastScrapedAtByPlatform?.[platform] ?? null,
    })).sort((a, b) => b.count - a.count || PLATFORMS.indexOf(a.platform) - PLATFORMS.indexOf(b.platform));
  });

  protected lastAnalysisLabel = computed(() => {
    const at = this.stats()?.lastAnalysisAt;
    return at ? formatRelativeTime(at) : 'Never';
  });

  protected lastAnalysisExact = computed(() => {
    const at = this.stats()?.lastAnalysisAt;
    return at ? formatDateTime(at) : 'Unknown';
  });

  protected lastScrapedLabels = computed(() => {
    const stats = this.stats();
    if (!stats) return PLATFORMS.map((p) => ({ platform: p, label: 'Never', exact: 'Unknown' }));
    return PLATFORMS.map((platform) => {
      const at = stats.lastScrapedAtByPlatform?.[platform] ?? null;
      return {
        platform,
        label: at ? formatRelativeTime(at) : 'Never',
        exact: at ? formatDateTime(at) : 'Unknown',
      };
    });
  });

  protected formatPlatform = formatPlatform;
  protected formatNumber = formatNumber;
  protected formatRelativeTime = formatRelativeTime;
  protected formatDateTime = formatDateTime;
  protected PLATFORMS = PLATFORMS;
  protected SinceOptions: Since[] = ['all', '24h', '7d'];
  protected SortOptions: PostSort[] = ['scrapedAt', 'score', 'postedAt'];
  protected DirectionOptions: Direction[] = ['desc', 'asc'];
}