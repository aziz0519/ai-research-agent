import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-signal-bar',
  template: `
    <div class="signal-bar">
      <div class="signal-bar__fill"
        [style.width]="clampedWidth()"
        aria-hidden="true"
      ></div>
      <span class="signal-bar__value">
        {{ clampedPercent() }}%
      </span>
    </div>
  `,
  styles: [],
  standalone: true,
})
export class SignalBar {
  @Input({ required: true }) percent!: number;

  clampedPercent(): number {
    if (this.percent === undefined || this.percent === null) {
      return 0;
    }
    return Math.max(0, Math.min(100, Math.round(this.percent)));
  }

  clampedWidth(): string {
    const p = this.clampedPercent();
    return `${p}%`;
  }
}
