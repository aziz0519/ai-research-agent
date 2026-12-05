import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { of, throwError, Subject } from 'rxjs';
import { vi } from 'vitest';
import { ScrapePage } from './scrape.page';
import { ApiService } from '../../core/api/api.service';
import { RunCycleService } from '../../shared/run-cycle/run-cycle.service';
import { StatsResponse, PostSummary, RunCycleResponse, PageResponse, Platform, PostQuery } from '../../core/api/api.models';
import { ApiRequestError } from '../../core/api/api-error';
import { statsFixture, postFixture, runCycleFixture, pageResponse } from '../../testing/fixtures';

@Component({
  imports: [ScrapePage],
  template: '<app-scrape-page></app-scrape-page>',
})
class ScrapePageHost {}

describe('ScrapePage', () => {
  let api: {
    getStats: ReturnType<typeof vi.fn>;
    getPosts: ReturnType<typeof vi.fn>;
    runCycle: ReturnType<typeof vi.fn>;
    getTrend: ReturnType<typeof vi.fn>;
    getTrends: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    api = {
      getStats: vi.fn(),
      getPosts: vi.fn(),
      runCycle: vi.fn(),
      getTrend: vi.fn(),
      getTrends: vi.fn(),
    };

    TestBed.configureTestingModule({
      imports: [ScrapePageHost],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiService, useValue: api },
      ],
    });
  });

  it('renders stats, platform cards, and recent posts', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Last analysis');
    expect(text).toContain('Last scraped by platform');
    expect(text).toContain('Platform cards');
    expect(text).toContain('Recent posts');
    expect(text).toContain('Fixture post');
    expect(text).toContain('Reddit');
    expect(text).toContain('programming');
    expect(text).toContain('420');
    expect(text).toContain('38');
  });

  it('renders platform cards with zero counts for missing platforms', async () => {
    api.getStats.mockReturnValue(
      of({ ...statsFixture, postsByPlatform: { REDDIT: 5 } as StatsResponse['postsByPlatform'] }),
    );
    api.getPosts.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Hacker News');
    expect(text).toContain('Product Hunt');
    expect(text).toContain('0');
  });

  it('filters posts by platform when select changes', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts
      .mockReturnValueOnce(of(pageResponse([postFixture])))
      .mockReturnValueOnce(of(pageResponse([])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const platformSelect = fixture.nativeElement.querySelector('.post-filters select') as HTMLSelectElement;
    platformSelect.value = 'HACKERNEWS';
    platformSelect.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(api.getPosts).toHaveBeenCalledTimes(2);
    const lastCall = api.getPosts.mock.calls[1][0] as PostQuery;
    expect(lastCall.platform).toBe('HACKERNEWS');
  });

  it('resets page to 0 when filter changes', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts
      .mockReturnValueOnce(of(pageResponse([postFixture], { page: 1, totalPages: 2, totalElements: 40 })))
      .mockReturnValueOnce(of(pageResponse([postFixture], { page: 1, totalPages: 2, totalElements: 40 })))
      .mockReturnValueOnce(of(pageResponse([])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const nextBtn = fixture.nativeElement.querySelector('.pagination__btn[aria-label="Next page"]') as HTMLButtonElement;
    expect(nextBtn).not.toBeNull();
    nextBtn.click();
    fixture.detectChanges();
    await fixture.whenStable();

    const sinceSelect = fixture.nativeElement.querySelectorAll('.post-filters select')[1] as HTMLSelectElement;
    sinceSelect.value = '24h';
    sinceSelect.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    await fixture.whenStable();

    const lastCall = api.getPosts.mock.calls[2][0] as PostQuery;
    expect(lastCall.page).toBe(0);
  });

  it('shows loading state for posts', () => {
    const pendingPosts = new Subject<PageResponse<PostSummary>>();
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(pendingPosts.asObservable());
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    const skeleton = fixture.nativeElement.querySelector('section[aria-busy="true"] .skeleton');
    expect(skeleton).not.toBeNull();
  });

  it('shows error state for failed posts load', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(throwError(() => new ApiRequestError(500, 'Posts down')));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('500');
    expect(text).toContain('Posts down');
    expect(text).toContain('Retry');
  });

  it('keeps the filter controls and selections during loading', async () => {
    const pending = new Subject<PageResponse<PostSummary>>();
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(pending);
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const selects = Array.from(host.querySelectorAll<HTMLSelectElement>('.post-filters select'));
    expect(selects.map((select) => select.value)).toEqual(['', 'all', 'scrapedAt', 'desc']);

    for (const [index, value] of ['HACKERNEWS', '24h', 'score', 'asc'].entries()) {
      const select = selects[index];
      select.focus();
      select.value = value;
      select.dispatchEvent(new Event('change'));
      fixture.detectChanges();
      expect(document.activeElement).toBe(select);
      expect(select.value).toBe(value);
    }

    expect(host.querySelector('.post-filters')?.closest('section')?.getAttribute('aria-busy')).toBe('true');
    pending.next(pageResponse([]));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(selects.map((select) => select.value)).toEqual(['HACKERNEWS', '24h', 'score', 'asc']);

    selects[0].value = '';
    selects[0].dispatchEvent(new Event('change'));
    expect(api.getPosts).toHaveBeenLastCalledWith(expect.objectContaining({ platform: undefined }));
  });

  it('clears the previous page after a failure and retries the requested page', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts
      .mockReturnValueOnce(of(pageResponse([postFixture], { totalElements: 25, totalPages: 2 })))
      .mockReturnValueOnce(throwError(() => new ApiRequestError(500, 'Posts down')))
      .mockReturnValueOnce(of(pageResponse([{ ...postFixture, title: 'Second page post' }], {
        page: 1, totalElements: 25, totalPages: 2,
      })));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    host.querySelector<HTMLButtonElement>('[aria-label="Next page"]')!.click();
    fixture.detectChanges();
    expect(host.textContent).toContain('Posts down');
    expect(host.textContent).not.toContain('Fixture post');
    expect(host.querySelector('app-pagination')).toBeNull();

    host.querySelector<HTMLButtonElement>('.error-state__retry')!.click();
    fixture.detectChanges();
    expect(api.getPosts).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 }));
    expect(host.textContent).toContain('Second page post');
  });

  it('runs a cycle and refreshes stats and posts', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
    api.runCycle.mockReturnValue(of(runCycleFixture));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const runButton = fixture.nativeElement.querySelector('app-run-cycle-button button') as HTMLButtonElement;
    runButton.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('Research cycle complete');
    expect(api.getStats).toHaveBeenCalledTimes(2);
    expect(api.getPosts).toHaveBeenCalledTimes(2);
  });

  it('marks panels busy while loading', async () => {
    const pendingStats = new Subject<StatsResponse>();
    const pendingPosts = new Subject<PageResponse<PostSummary>>();
    api.getStats.mockReturnValue(pendingStats.asObservable());
    api.getPosts.mockReturnValue(pendingPosts.asObservable());
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const panels = fixture.nativeElement.querySelectorAll('.panel') as NodeListOf<HTMLElement>;
    expect(Array.from(panels).some((panel) => panel.getAttribute('aria-busy') === 'true')).toBe(true);
  });

  it('renders empty posts state', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('No posts found');
  });

  it('shows pagination when posts exceed page size', async () => {
    api.getStats.mockReturnValue(of(statsFixture));
    api.getPosts.mockReturnValue(of(pageResponse([postFixture], { totalElements: 25, totalPages: 2 })));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('app-pagination')).not.toBeNull();
  });
});