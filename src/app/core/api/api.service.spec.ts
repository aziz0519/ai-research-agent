import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';

import { ApiService } from './api.service';
import { pageResponse, postFixture, runCycleFixture, statsFixture, trendDetailFixture } from '../../testing/fixtures';

describe('ApiService', () => {
  let api: ApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });

    api = TestBed.inject(ApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  it('getStats calls GET /api/stats', () => {
    api.getStats().subscribe();
    const request = http.expectOne('/api/stats');
    expect(request.request.method).toBe('GET');
    request.flush(statsFixture);
  });

  it('getTrends sends every defined query parameter', () => {
    api
      .getTrends({
        page: 2,
        size: 20,
        platform: 'REDDIT',
        since: '7d',
        sort: 'detectedAt',
        direction: 'desc',
      })
      .subscribe();
    const request = http.expectOne((candidate) => candidate.url === '/api/trends');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('20');
    expect(request.request.params.get('platform')).toBe('REDDIT');
    expect(request.request.params.get('since')).toBe('7d');
    expect(request.request.params.get('sort')).toBe('detectedAt');
    expect(request.request.params.get('direction')).toBe('desc');
    expect(request.request.params.has('category')).toBe(false);
    request.flush(pageResponse([]));
  });

  it('omits undefined, null, and empty query values', () => {
    api.getTrends({ page: 0, size: 20, platform: undefined, category: '' }).subscribe();
    const request = http.expectOne((candidate) => candidate.url === '/api/trends');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('20');
    expect(request.request.params.has('platform')).toBe(false);
    expect(request.request.params.has('category')).toBe(false);
    request.flush(pageResponse([]));
  });

  it('getTrend calls GET /api/trends/:id', () => {
    api.getTrend(42).subscribe();
    const request = http.expectOne('/api/trends/42');
    expect(request.request.method).toBe('GET');
    request.flush(trendDetailFixture);
  });

  it('getPosts sends paging and filters', () => {
    api
      .getPosts({ page: 1, size: 20, platform: 'HACKERNEWS', since: '24h', sort: 'score', direction: 'desc' })
      .subscribe();
    const request = http.expectOne((candidate) => candidate.url === '/api/posts');
    expect(request.request.params.get('page')).toBe('1');
    expect(request.request.params.get('platform')).toBe('HACKERNEWS');
    expect(request.request.params.get('since')).toBe('24h');
    expect(request.request.params.get('sort')).toBe('score');
    request.flush(pageResponse([postFixture]));
  });

  it('runCycle calls POST /api/scrape/run', () => {
    api.runCycle().subscribe();
    const request = http.expectOne('/api/scrape/run');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toBeNull();
    request.flush(runCycleFixture);
  });

  it('scrapePlatform posts to the selected platform endpoint', () => {
    api.scrapePlatform('REDDIT').subscribe();
    const request = http.expectOne('/api/scrape/platform/REDDIT');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toBeNull();
    request.flush([postFixture]);
  });
});
