import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { of, throwError, Subject } from 'rxjs';
import { vi } from 'vitest';
import { ScrapePage } from './scrape.page';
import { ApiService } from '../../core/api/api.service';
import { PostSummary, PageResponse } from '../../core/api/api.models';
import { ApiRequestError } from '../../core/api/api-error';
import { postFixture, runCycleFixture, pageResponse } from '../../testing/fixtures';

@Component({
  imports: [ScrapePage],
  template: '<app-scrape-page></app-scrape-page>',
})
class ScrapePageHost {}

describe('ScrapePage', () => {
  let api: {
    getPosts: ReturnType<typeof vi.fn>;
    runCycle: ReturnType<typeof vi.fn>;
    scrapePlatform: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    api = {
      getPosts: vi.fn(),
      runCycle: vi.fn(),
      scrapePlatform: vi.fn(),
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

  it('renders scrape actions, platform tabs, and recent posts', async () => {
    api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Run Full Cycle');
    expect(host.textContent).toContain('Scrape Reddit');
    expect(host.textContent).toContain('Scrape Hacker News');
    expect(host.textContent).toContain('Scrape Product Hunt');
    expect(host.textContent).toContain('Fixture post');
    expect(host.textContent).toContain('programming');
    expect(host.querySelectorAll('.platform-tab')).toHaveLength(4);

    const [reddit, hackerNews, productHunt] = host.querySelectorAll<HTMLButtonElement>('.scrape-platform-button');
    expect(reddit.disabled).toBe(false);
    for (const action of [hackerNews, productHunt]) {
      expect(action.disabled).toBe(true);
      action.click();
    }
    expect(api.scrapePlatform).not.toHaveBeenCalled();
  });

  it('filters posts with the platform tabs', async () => {
    api.getPosts
      .mockReturnValueOnce(of(pageResponse([postFixture])))
      .mockReturnValueOnce(of(pageResponse([])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    (fixture.nativeElement.querySelectorAll('.platform-tab')[2] as HTMLButtonElement).click();

    expect(api.getPosts).toHaveBeenCalledTimes(2);
    expect(api.getPosts.mock.calls[1][0]).toEqual(expect.objectContaining({ platform: 'HACKERNEWS', page: 0 }));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No posts to display');
  });

  it('resets paging when advanced filters change', async () => {
    api.getPosts
      .mockReturnValueOnce(of(pageResponse([postFixture], { page: 1, totalPages: 2, totalElements: 40 })))
      .mockReturnValueOnce(of(pageResponse([postFixture], { page: 1, totalPages: 2, totalElements: 40 })))
      .mockReturnValueOnce(of(pageResponse([])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('[aria-label="Next page"]') as HTMLButtonElement).click();
    const sinceSelect = fixture.nativeElement.querySelector('.post-filters select') as HTMLSelectElement;
    sinceSelect.value = '24h';
    sinceSelect.dispatchEvent(new Event('change'));

    expect(api.getPosts.mock.calls[2][0]).toEqual(expect.objectContaining({ page: 0, since: '24h' }));
  });

  it('keeps post controls available while the list loads', () => {
    const pending = new Subject<PageResponse<PostSummary>>();
    api.getPosts.mockReturnValue(pending.asObservable());
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelector('.recent-posts')?.getAttribute('aria-busy')).toBe('true');
    expect(host.querySelectorAll('.platform-tab')).toHaveLength(4);
    expect(host.querySelector('.posts-skeleton')).not.toBeNull();
  });

  it('shows and retries a post-load error', async () => {
    api.getPosts
      .mockReturnValueOnce(throwError(() => new ApiRequestError(500, 'Posts down')))
      .mockReturnValueOnce(of(pageResponse([{ ...postFixture, title: 'Recovered post' }])));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Posts down');
    (fixture.nativeElement.querySelector('.error-state__retry') as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Recovered post');
  });

  it('scrapes one platform and refreshes the current post list', async () => {
    api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
    api.scrapePlatform.mockReturnValue(of([postFixture]));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const buttons = fixture.nativeElement.querySelectorAll('.scrape-platform-button') as NodeListOf<HTMLButtonElement>;
    const button = Array.from(buttons).find((candidate) => candidate.textContent?.includes('Scrape Reddit'))!;
    button.click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(api.scrapePlatform).toHaveBeenCalledWith('REDDIT');
    expect(api.getPosts).toHaveBeenCalledTimes(2);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('1 post collected');
  });

  it('reports individual scrape errors without hiding the actions', async () => {
    api.getPosts.mockReturnValue(of(pageResponse([])));
    api.scrapePlatform.mockReturnValue(throwError(() => new ApiRequestError(500, 'Scraper unavailable')));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.scrape-platform-button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Scraper unavailable');
    expect(fixture.nativeElement.querySelectorAll('.scrape-platform-button')).toHaveLength(3);
  });

  it.each(['success', 'failure'])('blocks both cycle actions until the scrape settles (%s)', (outcome) => {
    const pending = new Subject<PostSummary[]>();
    api.getPosts.mockReturnValue(of(pageResponse([])));
    api.scrapePlatform.mockReturnValue(pending);
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const cycleActions = () =>
      Array.from(host.querySelectorAll<HTMLButtonElement>('app-run-cycle-button button, .empty-state__action-btn'));
    host.querySelector<HTMLButtonElement>('.scrape-platform-button')!.click();
    fixture.detectChanges();

    expect(cycleActions().map((button) => button.disabled)).toEqual([true, true]);
    cycleActions().forEach((button) => button.click());
    expect(api.runCycle).not.toHaveBeenCalled();

    if (outcome === 'success') {
      pending.next([]);
      pending.complete();
    } else {
      pending.error(new ApiRequestError(500, 'Scraper unavailable'));
    }
    fixture.detectChanges();

    expect(cycleActions().map((button) => button.disabled)).toEqual([false, false]);
  });

  it('runs a full cycle and refreshes posts', async () => {
    api.getPosts.mockReturnValue(of(pageResponse([postFixture])));
    api.runCycle.mockReturnValue(of(runCycleFixture));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('app-run-cycle-button button') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('Research cycle complete');
    expect(api.getPosts).toHaveBeenCalledTimes(2);
  });

  it('renders an empty post state and pagination when needed', async () => {
    api.getPosts
      .mockReturnValueOnce(of(pageResponse([])))
      .mockReturnValueOnce(of(pageResponse([postFixture], { totalElements: 25, totalPages: 2 })));
    const fixture = TestBed.createComponent(ScrapePageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('No posts to display');

    (fixture.nativeElement.querySelectorAll('.platform-tab')[1] as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('app-pagination')).not.toBeNull();
  });
});
