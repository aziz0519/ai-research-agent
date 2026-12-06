import { Component, inject, signal, computed, DestroyRef, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ActivatedRoute, Router } from '@angular/router';
import { convertToParamMap } from '@angular/router';
import { ApiService } from '../../core/api/api.service';
import { TrendSummary, Platform, PLATFORMS, TrendSort, Since } from '../../core/api/api.models';
import { PageHeader } from '../../shared/page-header/page-header';
import { Pagination } from '../../shared/pagination/pagination';
import { EmptyState } from '../../shared/empty-state/empty-state';
import { ErrorState } from '../../shared/error-state/error-state';
import { PlatformBadge } from '../../shared/platform-badge/platform-badge';
import { SignalBar } from '../../shared/signal-bar/signal-bar';
import { formatNumber, formatPlatform, formatRelativeTime, formatDateTime } from '../../core/format/format';
import { parsePlatform, parseSince, parseTrendSort, parsePage } from '../../core/api/query';

// Keep in sync with the supported categories in LlmAnalysisService's system prompt.
const TREND_CATEGORIES = ['AI/ML', 'DevTools', 'SaaS', 'Infrastructure', 'Security', 'Web3', 'Hardware', 'Other'];

type Filters = {
  page: number;
  platform: Platform | undefined;
  category: string | undefined;
  since: Since;
  sort: TrendSort;
};

@Component({
  selector: 'app-trends-page',
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    PageHeader,
    Pagination,
    EmptyState,
    ErrorState,
    PlatformBadge,
    SignalBar,
  ],
  templateUrl: './trends.page.html',
  styleUrl: './trends.page.css',
  standalone: true,
})
export class TrendsPage implements OnInit {
  private api = inject(ApiService);
  protected route = inject(ActivatedRoute);
  protected router = inject(Router);
  private destroyRef = inject(DestroyRef);

  protected trends = signal<TrendSummary[]>([]);
  protected totalElements = signal(0);
  protected totalPages = signal(0);
  protected loading = signal(false);
  protected error = signal<string | null>(null);
  protected errorStatus = signal<number | null>(null);
  protected requestId = 0;

  protected filters = signal<Filters>({
    page: 0,
    platform: undefined,
    category: undefined,
    since: 'all',
    sort: 'trendScore',
  });

  protected categoryOptions = computed(() => {
    const categories = new Set(TREND_CATEGORIES);
    const selected = this.filters().category;
    if (selected) categories.add(selected);
    return [...categories].sort((a, b) => a.localeCompare(b));
  });
  protected sinceOptions: { value: Since; label: string }[] = [
    { value: 'all', label: 'All time' },
    { value: '24h', label: 'Last 24h' },
    { value: '7d', label: 'Last 7 days' },
  ];
  protected sortOptions: { value: TrendSort; label: string }[] = [
    { value: 'trendScore', label: 'Trend Score' },
    { value: 'detectedAt', label: 'Newest' },
    { value: 'mentionCount', label: 'Mentions' },
  ];

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const page = parsePage(params.get('page'));
      const platform = parsePlatform(params.get('platform'));
      const category = params.get('category')?.trim() || undefined;
      const since = parseSince(params.get('since'));
      const sort = parseTrendSort(params.get('sort'));

      this.filters.set({ page, platform, category, since, sort });
      this.load();
    });
  }

  protected load(): void {
    this.loading.set(true);
    this.error.set(null);
    const requestId = ++this.requestId;

    const { page, platform, category, since, sort } = this.filters();
    const query = {
      page,
      size: 20,
      platform: platform ?? undefined,
      ...(category ? { category } : {}),
      since: since === 'all' ? undefined : since,
      sort,
      direction: 'desc' as const,
    };

    this.api.getTrends(query).subscribe({
      next: (data) => {
        if (requestId !== this.requestId) return;
        this.trends.set(data.content);
        this.totalElements.set(data.totalElements);
        this.totalPages.set(data.totalPages);
        this.loading.set(false);
      },
      error: (err) => {
        if (requestId !== this.requestId) return;
        this.error.set(err.message);
        this.errorStatus.set(err.status ?? null);
        this.loading.set(false);
      },
    });
  }

  protected onPlatformChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    const platform = value ? value as Platform : undefined;
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { platform: platform ?? null, page: 0 },
      queryParamsHandling: 'merge',
    });
  }

  protected onCategoryChange(value: string): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { category: value || null, page: 0 },
      queryParamsHandling: 'merge',
    });
  }

  protected onSinceChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value as Since;
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { since: value === 'all' ? null : value, page: 0 },
      queryParamsHandling: 'merge',
    });
  }

  protected onSortChange(event: Event): void {
    const value = (event.target as HTMLSelectElement).value as TrendSort;
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { sort: value === 'trendScore' ? null : value, page: 0 },
      queryParamsHandling: 'merge',
    });
  }

  protected onReset(): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {},
    });
  }

  protected hasFilters(): boolean {
    const { platform, category, since, sort } = this.filters();
    return platform !== undefined || category !== undefined || since !== 'all' || sort !== 'trendScore';
  }

  protected formatNumber = formatNumber;
  protected formatPlatform = formatPlatform;
  protected formatRelativeTime = formatRelativeTime;
  protected formatDateTime = formatDateTime;
  protected PLATFORMS = PLATFORMS;
}