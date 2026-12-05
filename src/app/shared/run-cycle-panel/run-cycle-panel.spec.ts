import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { vi } from 'vitest';
import { RunCyclePanel } from './run-cycle-panel';
import { RunCycleService } from '../run-cycle/run-cycle.service';
import { RunCycleResponse } from '../../core/api/api.models';

const runCycleFixture: RunCycleResponse = {
  scrapeResults: { REDDIT: 5, HACKERNEWS: 2, PRODUCTHUNT: 1 },
  analyzedPosts: 8,
  analysisId: 9,
};

@Component({
  imports: [RunCyclePanel],
  template: '<app-run-cycle-panel></app-run-cycle-panel>',
})
class RunCyclePanelHost {}

describe('RunCyclePanel', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RunCyclePanelHost],
    });
  });

  it('reports the in-flight status', () => {
    const runCycle = { running: signal(true), elapsedSeconds: signal(12), result: signal<RunCycleResponse | null>(null), error: signal<string | null>(null), start: vi.fn() };
    TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
    const fixture = TestBed.createComponent(RunCyclePanelHost);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('This can take a minute');
    expect(fixture.nativeElement.textContent).toContain('12s');
  });

  it('lists every platform count and fills missing keys with zero', () => {
    const runCycle = {
      running: signal(false),
      elapsedSeconds: signal(0),
      result: signal({ scrapeResults: { REDDIT: 5 }, analyzedPosts: 5, analysisId: 9 }),
      error: signal<string | null>(null),
      start: vi.fn(),
    };
    TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
    const fixture = TestBed.createComponent(RunCyclePanelHost);
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Reddit');
    expect(text).toContain('5');
    expect(text).toContain('Hacker News');
    expect(text).toContain('0');
    expect(text).toContain('Product Hunt');
    expect(text).toContain('5 posts analyzed');
    expect(text).toContain('Analysis #9');
  });

  it('says no new posts were found when every count is zero', () => {
    const runCycle = {
      running: signal(false),
      elapsedSeconds: signal(0),
      result: signal({ scrapeResults: {}, analyzedPosts: 0, analysisId: null }),
      error: signal<string | null>(null),
      start: vi.fn(),
    };
    TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
    const fixture = TestBed.createComponent(RunCyclePanelHost);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No new posts were found.');
  });

  it('renders an error with a retry action', () => {
    const runCycle = { running: signal(false), elapsedSeconds: signal(0), result: signal<RunCycleResponse | null>(null), error: signal('Cycle failed'), start: vi.fn() };
    TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
    const fixture = TestBed.createComponent(RunCyclePanelHost);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Cycle failed');
    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    expect(runCycle.start).toHaveBeenCalledOnce();
  });
});