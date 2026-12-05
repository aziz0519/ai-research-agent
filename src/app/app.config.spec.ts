import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { appConfig } from './app.config';
import { ApiService } from './core/api/api.service';
import { RunCycleService } from './shared/run-cycle/run-cycle.service';

describe('appConfig', () => {
  it('provides HTTP to app services and normalizes API errors', async () => {
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, provideHttpClientTesting()],
    });

    expect(TestBed.inject(RunCycleService)).toBeTruthy();
    const http = TestBed.inject(HttpTestingController);
    const result = firstValueFrom(TestBed.inject(ApiService).getStats());
    http.expectOne('/api/stats').flush(
      { message: 'Stats unavailable' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    await expect(result).rejects.toMatchObject({ status: 503, message: 'Stats unavailable' });
    http.verify();
  });
});
