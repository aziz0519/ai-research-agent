import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { vi } from 'vitest';
import { RunCycleButton } from './run-cycle-button';
import { RunCycleService } from '../run-cycle/run-cycle.service';

@Component({
  imports: [RunCycleButton],
  template: '<app-run-cycle-button></app-run-cycle-button>',
})
class RunCycleButtonHost {}

describe('RunCycleButton', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RunCycleButtonHost],
    });
  });

  it('calls start and shows the running state', () => {
    const runCycle = { running: signal(false), start: vi.fn() };
    TestBed.overrideProvider(RunCycleService, { useValue: runCycle });
    const fixture = TestBed.createComponent(RunCycleButtonHost);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector('button') as HTMLButtonElement;
    expect(button.textContent).toContain('Run research cycle');
    button.click();
    expect(runCycle.start).toHaveBeenCalledOnce();

    runCycle.running.set(true);
    fixture.detectChanges();
    expect(button.disabled).toBe(true);
    expect(button.textContent).toContain('Running...');
  });
});