import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { ApiRequestError } from './api-error';
import { apiErrorInterceptor } from './api-error.interceptor';
import { ApiService } from './api.service';

describe('apiErrorInterceptor', () => {
  let api: ApiService;
  let http: HttpTestingController;
  let consoleError: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined);

    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });

    api = TestBed.inject(ApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    consoleError.mockRestore();
  });

  it('preserves the backend ApiError message, status, and path', () => {
    let received: unknown;
    api.getStats().subscribe({ error: (error) => (received = error) });

    const request = http.expectOne('/api/stats');
    request.flush(
      {
        timestamp: '2026-12-05T12:00:00',
        status: 400,
        error: 'Bad Request',
        message: 'Invalid value for platform',
        path: '/api/stats',
      },
      { status: 400, statusText: 'Bad Request' },
    );

    expect(received).toBeInstanceOf(ApiRequestError);
    const error = received as ApiRequestError;
    expect(error.status).toBe(400);
    expect(error.message).toBe('Invalid value for platform');
    expect(error.path).toBe('/api/stats');
    expect(console.error).toHaveBeenCalled();
  });

  it('turns a network failure into a status 0 ApiRequestError', () => {
    let received: unknown;
    api.getStats().subscribe({ error: (error) => (received = error) });

    const request = http.expectOne('/api/stats');
    request.error(new ProgressEvent('error'));

    expect(received).toBeInstanceOf(ApiRequestError);
    const error = received as ApiRequestError;
    expect(error.status).toBe(0);
    expect(error.message).toBe('Cannot reach the backend. Check that the API is running.');
  });
});
