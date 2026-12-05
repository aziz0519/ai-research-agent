import { TestBed } from '@angular/core/testing';
import { of, throwError, Subject } from 'rxjs';
import { vi } from 'vitest';
import { RunCycleService } from './run-cycle.service';
import { ApiService } from '../../core/api/api.service';
import { RunCycleResponse } from '../../core/api/api.models';
import { ApiRequestError } from '../../core/api/api-error';
import { errorMessage } from '../../core/api/api-error';

const runCycleFixture: RunCycleResponse = {
  scrapeResults: { REDDIT: 5, HACKERNEWS: 2, PRODUCTHUNT: 1 },
  analyzedPosts: 8,
  analysisId: 9,
};

describe('RunCycleService', () => {
  let service: RunCycleService;
  let api: { runCycle: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    api = { runCycle: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        RunCycleService,
        { provide: ApiService, useValue: api },
      ],
    });
    service = TestBed.inject(RunCycleService);
  });

  it('starts a cycle, exposes the result, and emits completion', () => {
    const completed: RunCycleResponse[] = [];
    service.completed.subscribe((result) => completed.push(result));
    api.runCycle.mockReturnValue(of(runCycleFixture));

    service.start();

    expect(api.runCycle).toHaveBeenCalledOnce();
    expect(service.running()).toBe(false);
    expect(service.result()).toEqual(runCycleFixture);
    expect(completed).toEqual([runCycleFixture]);
  });

  it('ignores a second start while a cycle is running', () => {
    const pending = new Subject<RunCycleResponse>();
    api.runCycle.mockReturnValue(pending.asObservable());

    service.start();
    service.start();

    expect(api.runCycle).toHaveBeenCalledOnce();
    expect(service.running()).toBe(true);
    pending.next(runCycleFixture);
    pending.complete();
    expect(service.running()).toBe(false);
  });

  it('exposes the error message when the cycle fails', () => {
    api.runCycle.mockReturnValue(throwError(() => new ApiRequestError(500, 'Cycle failed')));

    service.start();

    expect(service.running()).toBe(false);
    expect(service.error()).toBe('Cycle failed');
    expect(service.result()).toBeNull();
  });

  it('tracks elapsed seconds while running', () => {
    vi.useFakeTimers();
    const pending = new Subject<RunCycleResponse>();
    api.runCycle.mockReturnValue(pending.asObservable());

    service.start();
    vi.advanceTimersByTime(2000);

    expect(service.elapsedSeconds()).toBe(2);
    pending.next(runCycleFixture);
    pending.complete();
    vi.useRealTimers();
  });
});