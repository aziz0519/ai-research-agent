import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import type { Observable } from 'rxjs';

import type {
  PageResponse,
  PostQuery,
  PostSummary,
  Platform,
  RunCycleResponse,
  StatsResponse,
  TrendDetail,
  TrendQuery,
  TrendSummary,
} from './api.models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  getStats(): Observable<StatsResponse> {
    return this.http.get<StatsResponse>('/api/stats');
  }

  getTrends(query: TrendQuery): Observable<PageResponse<TrendSummary>> {
    return this.http.get<PageResponse<TrendSummary>>('/api/trends', { params: this.params(query) });
  }

  getTrend(id: number): Observable<TrendDetail> {
    return this.http.get<TrendDetail>(`/api/trends/${id}`);
  }

  getPosts(query: PostQuery): Observable<PageResponse<PostSummary>> {
    return this.http.get<PageResponse<PostSummary>>('/api/posts', { params: this.params(query) });
  }

  runCycle(): Observable<RunCycleResponse> {
    return this.http.post<RunCycleResponse>('/api/scrape/run', null);
  }

  scrapePlatform(platform: Platform): Observable<PostSummary[]> {
    return this.http.post<PostSummary[]>(`/api/scrape/platform/${platform}`, null);
  }

  private params(query: object): HttpParams {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(query)) {
      if (value === undefined || value === null || value === '') {
        continue;
      }
      params = params.set(key, String(value));
    }
    return params;
  }
}
