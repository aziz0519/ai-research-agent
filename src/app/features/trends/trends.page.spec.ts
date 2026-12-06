import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, ActivatedRoute, Router, convertToParamMap, ParamMap } from '@angular/router';
import { of, throwError, Subject, BehaviorSubject } from 'rxjs';
import { vi } from 'vitest';
import { TrendsPage } from './trends.page';
import { ApiService } from '../../core/api/api.service';
import { TrendSummary, PageResponse, TrendSort, Since, Platform } from '../../core/api/api.models';
import { ApiRequestError } from '../../core/api/api-error';
import { statsFixture, trendSummary, pageResponse } from '../../testing/fixtures';

@Component({
  imports: [TrendsPage],
  template: '<app-trends-page></app-trends-page>',
})
class TrendsPageHost {}

describe('TrendsPage', () => {
  let api: {
    getTrends: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getTrend: ReturnType<typeof vi.fn>;
    getPosts: ReturnType<typeof vi.fn>;
    runCycle: ReturnType<typeof vi.fn>;
  };
  let router: Router;
  let route: any;
  let queryParams: BehaviorSubject<ParamMap>;

  beforeEach(() => {
    queryParams = new BehaviorSubject<ParamMap>(convertToParamMap({}));
    api = {
      getTrends: vi.fn(),
      getStats: vi.fn(),
      getTrend: vi.fn(),
      getPosts: vi.fn(),
      runCycle: vi.fn(),
    };
    route = { queryParamMap: queryParams.asObservable() };

    TestBed.configureTestingModule({
      imports: [TrendsPageHost],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ApiService, useValue: api },
        { provide: ActivatedRoute, useValue: route },
      ],
    });
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  it('loads the default filters and renders rows', async () => {
    queryParams.next(convertToParamMap({}));
    api.getTrends.mockReturnValue(of(pageResponse([trendSummary()], { page: 0, size: 20, totalElements: 23, totalPages: 2 })));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(api.getTrends).toHaveBeenCalledWith({
      page: 0,
      size: 20,
      platform: undefined,
      since: undefined,
      sort: 'trendScore',
      direction: 'desc',
    });
    const link = fixture.nativeElement.querySelector('.trend-card__title') as HTMLAnchorElement | null;
    expect(link).not.toBeNull();
    expect(link!.textContent).toContain('Open source agent frameworks');
    expect(link!.getAttribute('href')).toBe('/trends/1');
    expect(fixture.nativeElement.textContent).toContain('1-20 of 23');
  });

  it('writes a platform change to the router and resets the page', async () => {
    queryParams.next(convertToParamMap({}));
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const select = fixture.nativeElement.querySelector('select#platform') as HTMLSelectElement;
    select.value = 'REDDIT';
    select.dispatchEvent(new Event('change'));

    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: route,
      queryParams: { platform: 'REDDIT', page: 0 },
      queryParamsHandling: 'merge',
    });
  });

  it('filters by category and sends the category in the query', async () => {
    queryParams.next(convertToParamMap({}));
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const select = fixture.nativeElement.querySelector('select#category') as HTMLSelectElement;
    expect(select.options[0].textContent).toBe('All Categories');
    expect(Array.from(select.options, (option) => option.value)).toContain('Security');
    select.value = 'Security';
    select.dispatchEvent(new Event('change'));

    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: route,
      queryParams: { category: 'Security', page: 0 },
      queryParamsHandling: 'merge',
    });

    queryParams.next(convertToParamMap({ category: 'Security' }));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(api.getTrends).toHaveBeenLastCalledWith(expect.objectContaining({ category: 'Security' }));
    expect(select.value).toBe('Security');
    expect(Array.from(select.options, (option) => option.value)).toContain('DevTools');

    queryParams.next(convertToParamMap({ category: 'Legacy category', page: '2' }));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(select.value).toBe('Legacy category');
    expect(Array.from(select.options, (option) => option.value)).toContain('Security');
  });

  it('parses invalid query values to defaults', async () => {
    queryParams.next(convertToParamMap({ platform: 'garbage', page: '-4', since: 'nope', sort: 'nope' }));
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(api.getTrends).toHaveBeenCalledWith({
      page: 0,
      size: 20,
      platform: undefined,
      since: undefined,
      sort: 'trendScore',
      direction: 'desc',
    });
  });

  it('resets every filter from the URL', async () => {
    queryParams.next(convertToParamMap({ platform: 'REDDIT', since: '24h', sort: 'detectedAt', page: '2' }));
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.filters__reset') as HTMLButtonElement).click();
    expect(router.navigate).toHaveBeenCalledWith([], { relativeTo: route, queryParams: {} });
  });

  it('renders an empty result with a reset action', async () => {
    queryParams.next(convertToParamMap({}));
    api.getTrends.mockReturnValue(of(pageResponse([])));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('No trends match these filters');
  });

  it('renders the API error and retries with the current filters', async () => {
    queryParams.next(convertToParamMap({ page: '2', platform: 'REDDIT', since: '7d', sort: 'detectedAt' }));
    api.getTrends.mockReturnValue(throwError(() => new ApiRequestError(400, 'Invalid value')));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('400');
    expect(text).toContain('Invalid value');

    (fixture.nativeElement.querySelector('app-error-state button') as HTMLButtonElement).click();
    expect(api.getTrends).toHaveBeenCalledTimes(2);
    expect(api.getTrends).toHaveBeenLastCalledWith({
      page: 2, size: 20, platform: 'REDDIT', since: '7d', sort: 'detectedAt', direction: 'desc',
    });
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('keeps the table busy while a new page loads', async () => {
    queryParams.next(convertToParamMap({}));
    const pending = new Subject<PageResponse<TrendSummary>>();
    api.getTrends
      .mockReturnValueOnce(of(pageResponse([trendSummary()])))
      .mockReturnValueOnce(pending.asObservable());
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    queryParams.next(convertToParamMap({ page: '1' }));
    fixture.detectChanges();
    await fixture.whenStable();

    const wrapper = fixture.nativeElement.querySelector('.trends-content') as HTMLElement;
    expect(wrapper.getAttribute('aria-busy')).toBe('true');
    expect(wrapper.textContent).toContain('Open source agent frameworks');
  });

  it('ignores a superseded response', async () => {
    const first = new Subject<PageResponse<TrendSummary>>();
    const second = new Subject<PageResponse<TrendSummary>>();
    api.getTrends
      .mockReturnValueOnce(first.asObservable())
      .mockReturnValueOnce(second.asObservable());
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();

    queryParams.next(convertToParamMap({ platform: 'REDDIT' }));
    fixture.detectChanges();

    second.next(pageResponse([trendSummary({ id: 2, topic: 'Newest result' })]));
    second.complete();
    first.next(pageResponse([trendSummary({ id: 1, topic: 'Stale result' })]));
    first.complete();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('Newest result');
    expect(fixture.nativeElement.textContent).not.toContain('Stale result');
  });

  it('returns from an out-of-range page without resetting filters', () => {
    queryParams.next(convertToParamMap({ page: '9', platform: 'REDDIT' }));
    api.getTrends.mockReturnValue(of(pageResponse([], { page: 9, size: 20, totalElements: 23, totalPages: 2 })));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).not.toContain('No trends match these filters');
    const previous = fixture.nativeElement.querySelector('app-pagination button[aria-label="Previous page"]') as HTMLButtonElement;
    previous.click();
    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: route,
      queryParams: { page: 1 },
      queryParamsHandling: 'merge',
    });
  });

  it('navigates to the next page', async () => {
    queryParams.next(convertToParamMap({}));
    api.getTrends.mockReturnValue(of(pageResponse([trendSummary()], { page: 0, size: 20, totalElements: 23, totalPages: 2 })));
    const fixture = TestBed.createComponent(TrendsPageHost);
    fixture.detectChanges();
    await fixture.whenStable();

    const buttons = fixture.nativeElement.querySelectorAll('app-pagination button') as NodeListOf<HTMLButtonElement>;
    buttons[1].click();
    expect(router.navigate).toHaveBeenCalledWith([], {
      relativeTo: route,
      queryParams: { page: 1 },
      queryParamsHandling: 'merge',
    });
  });
});