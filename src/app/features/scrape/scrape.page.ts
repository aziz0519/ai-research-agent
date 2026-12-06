import { Component, inject, signal, DestroyRef, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { ApiService } from '../../core/api/api.service';
import { RunCycleService } from '../../shared/run-cycle/run-cycle.service';
import { PostSummary, PageResponse, Platform, PLATFORMS, PostQuery, Since, PostSort, Direction } from '../../core/api/api.models';
import { PageHeader } from '../../shared/page-header/page-header';
import { PlatformBadge } from '../../shared/platform-badge/platform-badge';
import { EmptyState } from '../../shared/empty-state/empty-state';
import { ErrorState } from '../../shared/error-state/error-state';
import { RunCyclePanel } from '../../shared/run-cycle-panel/run-cycle-panel';
import { RunCycleButton } from '../../shared/run-cycle-button/run-cycle-button';
import { Pagination } from '../../shared/pagination/pagination';
import { formatNumber, formatPlatform, formatRelativeTime } from '../../core/format/format';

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

  protected posts = signal<PostSummary[]>([]);
  protected postsLoading = signal(false);
  protected postsError = signal<string | null>(null);
  protected postsErrorStatus = signal<number | null>(null);
  protected scrapingPlatform = signal<Platform | null>(null);
  protected scrapeFeedback = signal<string | null>(null);
  protected scrapeError = signal<string | null>(null);

  protected page = signal(0);
  protected size = signal(20);
  protected totalElements = signal(0);
  protected totalPages = signal(0);

  protected platformFilter = signal<Platform | null>(null);
  protected sinceFilter = signal<Since>('all');
  protected sortFilter = signal<PostSort>('scrapedAt');
  protected directionFilter = signal<Direction>('desc');

  private postsRequestId = 0;

  ngOnInit(): void {
    this.loadPosts();
    this.runCycle.completed.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.refresh();
    });
  }

  protected refresh(): void {
    this.loadPosts();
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

  protected onPlatformTabChange(platform: Platform | null): void {
    this.platformFilter.set(platform);
    this.onFilterChange();
  }

  protected canScrape(platform: Platform): boolean {
    return platform === 'REDDIT';
  }

  protected scrapePlatform(platform: Platform): void {
    if (!this.canScrape(platform) || this.scrapingPlatform() !== null || this.runCycle.running()) {
      return;
    }

    this.scrapingPlatform.set(platform);
    this.scrapeFeedback.set(null);
    this.scrapeError.set(null);
    this.api.scrapePlatform(platform).subscribe({
      next: (posts) => {
        const noun = posts.length === 1 ? 'post' : 'posts';
        this.scrapeFeedback.set(`${formatPlatform(platform)} scrape complete · ${formatNumber(posts.length)} ${noun} collected`);
        this.scrapingPlatform.set(null);
        this.loadPosts();
      },
      error: (err) => {
        this.scrapeError.set(err.message);
        this.scrapingPlatform.set(null);
      },
    });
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

  protected formatPlatform = formatPlatform;
  protected formatNumber = formatNumber;
  protected formatRelativeTime = formatRelativeTime;
  protected PLATFORMS = PLATFORMS;
  protected SinceOptions: Since[] = ['all', '24h', '7d'];
  protected SortOptions: PostSort[] = ['scrapedAt', 'score', 'postedAt'];
  protected DirectionOptions: Direction[] = ['desc', 'asc'];
}