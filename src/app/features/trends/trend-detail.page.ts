import { Component, inject, signal, computed, DestroyRef, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ActivatedRoute } from '@angular/router';
import { ApiService } from '../../core/api/api.service';
import { TrendDetail, Platform, RelatedPost } from '../../core/api/api.models';
import { PageHeader } from '../../shared/page-header/page-header';
import { EmptyState } from '../../shared/empty-state/empty-state';
import { ErrorState } from '../../shared/error-state/error-state';
import { PlatformBadge } from '../../shared/platform-badge/platform-badge';
import { SignalBar } from '../../shared/signal-bar/signal-bar';
import { Icon } from '../../shared/icon/icon';
import { formatNumber, formatPlatform, formatRelativeTime, formatDateTime } from '../../core/format/format';

@Component({
  selector: 'app-trend-detail-page',
  imports: [
    CommonModule,
    RouterLink,
    PageHeader,
    EmptyState,
    ErrorState,
    PlatformBadge,
    SignalBar,
    Icon,
  ],
  templateUrl: './trend-detail.page.html',
  styleUrl: './trend-detail.page.css',
  standalone: true,
})
export class TrendDetailPage implements OnInit {
  private api = inject(ApiService);
  private route = inject(ActivatedRoute);
  private destroyRef = inject(DestroyRef);

  protected trend = signal<TrendDetail | null>(null);
  protected loading = signal(false);
  protected error = signal<string | null>(null);
  protected errorStatus = signal<number | null>(null);
  protected notFound = signal(false);
  protected requestId = 0;

  protected formatNumber = formatNumber;
  protected formatPlatform = formatPlatform;
  protected formatRelativeTime = formatRelativeTime;
  protected formatDateTime = formatDateTime;

  protected unresolvedCount = computed(() => this.trend()?.unresolvedRelatedIds?.length ?? 0);

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const idStr = params.get('id');
      const id = idStr ? parseInt(idStr, 10) : NaN;

      if (!Number.isInteger(id) || id <= 0) {
        this.notFound.set(true);
        this.loading.set(false);
        this.trend.set(null);
        this.error.set(null);
        this.errorStatus.set(null);
        return;
      }

      this.load(id);
    });
  }

  private load(id: number): void {
    this.loading.set(true);
    this.error.set(null);
    this.errorStatus.set(null);
    this.notFound.set(false);
    this.trend.set(null);
    const requestId = ++this.requestId;

    this.api.getTrend(id).subscribe({
      next: (data) => {
        if (requestId !== this.requestId) return;
        this.trend.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        if (requestId !== this.requestId) return;
        if (err.status === 404) {
          this.notFound.set(true);
          this.error.set(null);
          this.errorStatus.set(null);
        } else {
          this.error.set(err.message);
          this.errorStatus.set(err.status ?? null);
        }
        this.loading.set(false);
      },
    });
  }

  protected retry(): void {
    const idStr = this.route.snapshot.paramMap.get('id');
    const id = idStr ? parseInt(idStr, 10) : NaN;
    if (Number.isInteger(id) && id > 0) {
      this.load(id);
    }
  }
}