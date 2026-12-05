import { Component, inject } from '@angular/core';
import { RunCycleService } from '../run-cycle/run-cycle.service';
import { Icon } from '../../shared/icon/icon';

@Component({
  selector: 'app-run-cycle-button',
  imports: [Icon],
  template: `
    <button
      class="run-cycle-button"
      [disabled]="runCycle.running()"
      (click)="runCycle.start()"
      type="button"
    >
      @if (runCycle.running()) {
        <span class="spinner" aria-hidden="true"></span>
        <span>Running...</span>
      } @else {
        <app-icon name="play" aria-hidden="true"></app-icon>
        <span>Run research cycle</span>
      }
    </button>
  `,
  styles: [],
  standalone: true,
})
export class RunCycleButton {
  runCycle = inject(RunCycleService);
}