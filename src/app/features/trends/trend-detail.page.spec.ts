import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, ActivatedRoute, Router, convertToParamMap, ParamMap } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { of, throwError, Subject, BehaviorSubject } from 'rxjs';
import { vi } from 'vitest';
import { TrendDetailPage } from './trend-detail.page';
import { ApiService } from '../../core/api/api.service';
import { TrendDetail, TrendSummary } from '../../core/api/api.models';
import { ApiRequestError } from '../../core/api/api-error';
import { trendDetailFixture, trendSummary, pageResponse } from '../../testing/fixtures';

@Component({
  imports: [TrendDetailPage],
  template: '<app-trend-detail-page></app-trend-detail-page>',
})
class TrendDetailPageHost {}

describe('TrendDetailPage', () => {
  let api: {
    getTrends: ReturnType<typeof vi.fn>;
    getStats: ReturnType<typeof vi.fn>;
    getTrend: ReturnType<typeof vi.fn>;
    getPosts: ReturnType<typeof vi.fn>;
    runCycle: ReturnType<typeof vi.fn>;
  };
  let router: Router;
  let route: any;
  let params: BehaviorSubject<ParamMap>;

  beforeEach(() => {
    params = new BehaviorSubject<ParamMap>(convertToParamMap({ id: '1' }));
    api = {
      getTrends: vi.fn(),
      getStats: vi.fn(),
      getTrend: vi.fn(),
      getPosts: vi.fn(),
      runCycle: vi.fn(),
    };
    route = { paramMap: params.asObservable(), get snapshot() { return { paramMap: params.value }; } };

    TestBed.configureTestingModule({
      imports: [TrendDetailPageHost],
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

  it('renders the summary, reasoning, and related posts in a new tab', async () => {
    params.next(convertToParamMap({ id: '1' }));
    api.getTrend.mockReturnValue(of(trendDetailFixture));
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Open source agent frameworks');
    expect(text).toContain('The reasoning behind this trend is a real cluster of related posts.');
    const link = fixture.nativeElement.querySelector('.rp a') as HTMLAnchorElement;
    expect(link.getAttribute('target')).toBe('_blank');
    expect(link.getAttribute('rel')).toBe('noopener noreferrer');
  });

  it('renders the empty related-post message', async () => {
    params.next(convertToParamMap({ id: '1' }));
    api.getTrend.mockReturnValue(of({ ...trendDetailFixture, relatedPosts: [] }));
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('No related posts were resolved for this trend.');
  });

  it('renders the not-found state for a 404', async () => {
    params.next(convertToParamMap({ id: '999' }));
    api.getTrend.mockReturnValue(throwError(() => new ApiRequestError(404, 'Trend not found')));
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Trend not found');
    expect(text).not.toContain('Retry');
  });

  it.each(['abc', '1.5', '12abc', '1\n', '0', '9007199254740992'])('skips the request for invalid id %j', async (id) => {
    params.next(convertToParamMap({ id }));
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(api.getTrend).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('Trend not found');
  });

  it('reloads when the route id changes', async () => {
    params.next(convertToParamMap({ id: '1' }));
    api.getTrend.mockReturnValue(of(trendDetailFixture));
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    params.next(convertToParamMap({ id: '2' }));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(api.getTrend).toHaveBeenCalledWith(1);
    expect(api.getTrend).toHaveBeenCalledWith(2);
  });

  it('shows skeleton while loading', async () => {
    params.next(convertToParamMap({ id: '1' }));
    const pending = new Subject<TrendDetail>();
    api.getTrend.mockReturnValue(pending.asObservable());
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    const skeleton = fixture.nativeElement.querySelector('.dp__s');
    expect(skeleton).not.toBeNull();
  });

  it('shows error with retry for non-404 errors', async () => {
    params.next(convertToParamMap({ id: '1' }));
    api.getTrend.mockReturnValue(throwError(() => new ApiRequestError(500, 'Server error')));
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();
    await fixture.whenStable();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('500');
    expect(text).toContain('Server error');
    expect(text).toContain('Retry');

    api.getTrend.mockReturnValue(of(trendDetailFixture));
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.error-state__retry')!.click();
    fixture.detectChanges();
    expect(api.getTrend).toHaveBeenCalledTimes(2);
    expect(api.getTrend).toHaveBeenLastCalledWith(1);
    expect(fixture.nativeElement.textContent).toContain(trendDetailFixture.topic);
  });

  it('ignores a pending response when the route changes to an invalid ID', () => {
    const pending = new Subject<TrendDetail>();
    api.getTrend.mockReturnValue(pending);
    const fixture = TestBed.createComponent(TrendDetailPageHost);
    fixture.detectChanges();

    params.next(convertToParamMap({ id: '1.5' }));
    pending.next(trendDetailFixture);
    fixture.detectChanges();
    expect(api.getTrend).toHaveBeenCalledTimes(1);
    expect(fixture.nativeElement.textContent).toContain('Trend not found');
    expect(fixture.nativeElement.textContent).not.toContain(trendDetailFixture.topic);
  });
});

describe('Trend detail back links', () => {
  it.each([0, 1])('returns to the trends list from the not-found page using link %i', async (index) => {
    const trend = trendSummary();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        { provide: ApiService, useValue: { getTrends: () => of(pageResponse([trend])) } },
      ],
    });
    const harness = await RouterTestingHarness.create('/trends/invalid');
    const links = harness.routeNativeElement!.querySelectorAll<HTMLAnchorElement>('a[href="/trends"]');
    expect(links).toHaveLength(2);
    links[index].click();
    await harness.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe('/trends');
    expect(harness.routeNativeElement?.textContent).toContain(trend.topic);
  });
});