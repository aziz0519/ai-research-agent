import { Injectable, signal, inject } from '@angular/core';
import { Subject } from 'rxjs';
import { ApiService } from '../../core/api/api.service';
import { ApiRequestError, errorMessage } from '../../core/api/api-error';
import { RunCycleResponse } from '../../core/api/api.models';

@Injectable({ providedIn: 'root' })
export class RunCycleService {
  running = signal(false);
  result = signal<RunCycleResponse | null>(null);
  error = signal<string | null>(null);
  elapsedSeconds = signal(0);

  completed = new Subject<RunCycleResponse>();

  private api = inject(ApiService);
  private intervalId: ReturnType<typeof setInterval> | null = null;
  private startTime = 0;

  start(): void {
    if (this.running()) {
      return;
    }

    this.result.set(null);
    this.error.set(null);
    this.running.set(true);
    this.startTime = Date.now();
    this.elapsedSeconds.set(0);

    this.intervalId = setInterval(() => {
      this.elapsedSeconds.set(Math.floor((Date.now() - this.startTime) / 1000));
    }, 1000);

    this.api.runCycle().subscribe({
      next: (response) => {
        this.stopInterval();
        this.result.set(response);
        this.running.set(false);
        this.completed.next(response);
      },
      error: (err) => {
        this.stopInterval();
        this.error.set(errorMessage(err));
        this.running.set(false);
      },
    });
  }

  private stopInterval(): void {
    if (this.intervalId !== null) {
      clearInterval(this.intervalId);
      this.intervalId = null;
    }
  }
}