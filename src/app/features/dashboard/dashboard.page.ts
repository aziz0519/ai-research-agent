import { Component, inject, signal, computed, DestroyRef, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api/api.service';
import { RunCycleService } from '../../shared/run-cycle/run-cycle.service';
import { StatsResponse, TrendSummary, PageResponse, Platform, PLATFORMS } from '../../core/api/api.models';
import { PageHeader } from '../../shared/page-header/page-header';
import { StatTile } from '../../shared/stat-tile/stat-tile';
import { PlatformBadge } from '../../shared/platform-badge/platform-badge';
import { SignalBar } from '../../shared/signal-bar/signal-bar';
import { EmptyState } from '../../shared/empty-state/empty-state';
import { ErrorState } from '../../shared/error-state/error-state';
import { RunCyclePanel } from '../../shared/run-cycle-panel/run-cycle-panel';
import { RunCycleButton } from '../../shared/run-cycle-button/run-cycle-button';
import { formatNumber, formatPercent, formatPlatform, formatRelativeTime, formatDateTime } from '../../core/format/format';

@Component({
  selector: 'app-dashboard-page',
  imports: [
    CommonModule,
    RouterLink,
    PageHeader,
    StatTile,
    PlatformBadge,
    SignalBar,
    EmptyState,
    ErrorState,
    RunCyclePanel,
    RunCycleButton,
  ],
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.css',
  standalone: true,
})
export class DashboardPage implements OnInit {
  private api = inject(ApiService);
  private destroyRef = inject(DestroyRef);
  protected runCycle = inject(RunCycleService);

  protected stats = signal<StatsResponse | null>(null);
  protected trends = signal<TrendSummary[]>([]);
  protected statsLoading = signal(false);
  protected trendsLoading = signal(false);
  protected statsError = signal<string | null>(null);
  protected trendsError = signal<string | null>(null);
  protected lastUpdated = signal<Date | null>(null);

  private statsRequestId = 0;
  private trendsRequestId = 0;

  ngOnInit(): void {
    this.loadStats();
    this.loadTrends();
    this.runCycle.completed.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.refresh();
    });
  }

  protected refresh(): void {
    this.loadStats();
    this.loadTrends();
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
        this.statsLoading.set(false);
      },
    });
  }

  protected loadTrends(): void {
    this.trendsLoading.set(true);
    this.trendsError.set(null);
    const requestId = ++this.trendsRequestId;

    this.api.getTrends({ page: 0, size: 10, sort: 'trendScore', direction: 'desc' }).subscribe({
      next: (data) => {
        if (requestId !== this.trendsRequestId) return;
        this.trends.set(data.content);
        this.trendsLoading.set(false);
        this.lastUpdated.set(new Date());
      },
      error: (err) => {
        if (requestId !== this.trendsRequestId) return;
        this.trendsError.set(err.message);
        this.trendsLoading.set(false);
      },
    });
  }

  protected totalPosts = computed(() => this.stats()?.totalPosts ?? 0);
  protected activeTrends = computed(() => this.stats()?.activeTrends ?? 0);
  protected totalTrends = computed(() => this.stats()?.totalTrends ?? 0);
  protected lastAnalysisLabel = computed(() => {
    const at = this.stats()?.lastAnalysisAt;
    return at ? formatRelativeTime(at) : 'Never';
  });
  protected lastAnalysisExact = computed(() => {
    const at = this.stats()?.lastAnalysisAt;
    return at ? formatDateTime(at) : 'Unknown';
  });

  protected platformRows = computed(() => {
    const stats = this.stats();
    if (!stats) return [];

    const total = this.totalPosts();
    return PLATFORMS.map((platform) => ({
      platform,
      count: stats.postsByPlatform?.[platform] ?? 0,
      percent: total > 0 ? Math.round(((stats.postsByPlatform?.[platform] ?? 0) / total) * 100) : 0,
    })).sort((a, b) => b.count - a.count || PLATFORMS.indexOf(a.platform) - PLATFORMS.indexOf(b.platform));
  });

  protected formatPlatform = formatPlatform;
  protected formatNumber = formatNumber;
  protected formatPercent = formatPercent;
  protected formatRelativeTime = formatRelativeTime;
  protected formatDateTime = formatDateTime;
  protected PLATFORMS = PLATFORMS;
}