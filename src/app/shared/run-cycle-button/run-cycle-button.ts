import { Component, inject, Input } from '@angular/core';
import { RunCycleService } from '../run-cycle/run-cycle.service';
import { Icon } from '../../shared/icon/icon';

@Component({
  selector: 'app-run-cycle-button',
  imports: [Icon],
  template: `
    <button
      class="run-cycle-button"
      [disabled]="disabled || runCycle.running()"
      (click)="runCycle.start()"
      type="button"
    >
      @if (runCycle.running()) {
        <span class="spinner" aria-hidden="true"></span>
        <span>Running...</span>
      } @else {
        <app-icon name="play" aria-hidden="true"></app-icon>
        <span>{{ label }}</span>
      }
    </button>
  `,
  styles: [],
  standalone: true,
})
export class RunCycleButton {
  runCycle = inject(RunCycleService);
  @Input() label = 'Run research cycle';
  @Input() disabled = false;
}