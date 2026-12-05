import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { of, throwError, Subject } from 'rxjs';
import { vi } from 'vitest';
import { DashboardPage } from './dashboard.page';
import { ApiService } from '../../core/api/api.service';
import { RunCycleService } from '../../shared/run-cycle/run-cycle.service';
import { StatsResponse, TrendSummary, RunCycleResponse, PageResponse, Platform } from '../../core/api/api.models';
import { ApiRequestError } from '../../core/api/api-error';
import { statsFixture, trendSummary, runCycleFixture, pageResponse } from '../../testing/fixtures';

@Component({
  imports: [DashboardPage],
  template: '<app-dashboard-page></app-dashboard-page>',
})
class DashboardPageHost {}

describe('DashboardPage', () => {
  let api: {
    getStats: ReturnType<typeof vi.fn>;
    getTrends: ReturnType<typeof vi.fn>;
    runCycle: ReturnType<typeof vi.fn>;
    getTrend: ReturnType<typeof vi.fn>;
    getPosts: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    api = {
      getStats: vi.fn(),
      getTrends: vi.fn(),
      runCycle: vi.fn(),
      getTrend: vi.fn(),
      getPosts: vi.fn(),
    };

    TestBed.configureTestingModule({
      imports: [DashboardPageHost],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiService, useValue: api },
      ],
    });
  });

  it('renders stats, platform bars, and top trends', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getTrends.mockReturnValue(of(pageResponse([trendSummary()])));
    const fixture = TestBed.createComponent(DashboardPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('1,234');
    expect(text).toContain('7');
    expect(text).toContain('42');
    expect(text).toContain('Posts by platform');
    expect(text).toContain('Reddit');
    expect(text).toContain('Hacker News');
    expect(text).toContain('Product Hunt');
    const trendLink = fixture.nativeElement.querySelector('.trend-list a') as HTMLAnchorElement;
    expect(trendLink.textContent).toContain('Open source agent frameworks');
    expect(trendLink.getAttribute('href')).toBe('/trends/1');
  });

  it('shows a stats error without hiding successful trends', async () => {
    api.getStats.mockReturnValue(throwError(() => new ApiRequestError(500, 'Stats down')));
    api.getTrends.mockReturnValue(of(pageResponse([trendSummary()])));
    const fixture = TestBed.createComponent(DashboardPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Stats down');
    expect(text).toContain('Open source agent frameworks');
  });

  it('renders a missing platform count as zero', async () => {
    api.getStats.mockReturnValue(
      of({ ...statsFixture, postsByPlatform: { REDDIT: 5 } as StatsResponse['postsByPlatform'] }),
    );
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(DashboardPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const rows = Array.from(fixture.nativeElement.querySelectorAll('.platform-bar')) as HTMLElement[];
    const productHunt = rows.find((row) => row.textContent?.includes('Product Hunt'));
    expect(productHunt?.textContent).toContain('0');
  });

  it('renders an empty trends state', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(DashboardPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('No trends yet');
  });

  it('runs a cycle and refreshes stats and trends', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getTrends.mockReturnValue(of(pageResponse([trendSummary()])));
    api.runCycle.mockReturnValue(of(runCycleFixture));
    const fixture = TestBed.createComponent(DashboardPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const runButton = fixture.nativeElement.querySelector('app-run-cycle-button button') as HTMLButtonElement;
    runButton.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('Research cycle complete');
    expect(api.getStats).toHaveBeenCalledTimes(2);
    expect(api.getTrends).toHaveBeenCalledTimes(2);
  });

  it('marks the panels busy while loading', async () => {
    const pendingStats = new Subject<StatsResponse>();
    const pendingTrends = new Subject<PageResponse<TrendSummary>>();
    api.getStats.mockReturnValue(pendingStats.asObservable());
    api.getTrends.mockReturnValue(pendingTrends.asObservable());
    const fixture = TestBed.createComponent(DashboardPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const panels = fixture.nativeElement.querySelectorAll('.panel') as NodeListOf<HTMLElement>;
    expect(Array.from(panels).some((panel) => panel.getAttribute('aria-busy') === 'true')).toBe(true);
  });
});