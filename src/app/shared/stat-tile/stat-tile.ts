import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-stat-tile',
  template: `
    <article class="stat-tile" [attr.data-tone]="tone">
      <span class="stat-tile__icon" aria-hidden="true">{{ icon }}</span>
      <span class="stat-tile__value">{{ value }}</span>
      <span class="stat-tile__label">{{ label }}</span>
      @if (caption) {
        <span class="stat-tile__caption">{{ caption }}</span>
      }
    </article>
  `,
  styles: [`
    :host {
      display: block;
      min-width: 0;
    }

    .stat-tile {
      display: flex;
      min-height: 150px;
      flex-direction: column;
      align-items: flex-start;
      padding: 20px;
      background: var(--color-surface);
      border: 1px solid var(--color-border);
      border-radius: 12px;
    }

    .stat-tile__icon {
      display: grid;
      width: 36px;
      height: 36px;
      margin-bottom: 14px;
      place-items: center;
      color: var(--tile-tone, #7568f4);
      background: color-mix(in srgb, var(--tile-tone, #7568f4) 14%, transparent);
      border-radius: 9px;
      font-size: 17px;
      line-height: 1;
    }

    .stat-tile__value {
      color: var(--color-text);
      font-size: 24px;
      font-weight: 650;
      line-height: 1.15;
      letter-spacing: -0.025em;
      font-variant-numeric: tabular-nums;
    }

    .stat-tile__label {
      margin-top: 6px;
      color: var(--color-text-muted);
      font-size: 12px;
      font-weight: 600;
      letter-spacing: 0.045em;
      text-transform: uppercase;
    }

    .stat-tile__caption {
      margin-top: 4px;
      color: var(--color-text-muted);
      font-size: 12px;
    }

    .stat-tile[data-tone="violet"] { --tile-tone: #7568f4; }
    .stat-tile[data-tone="purple"] { --tile-tone: #a855f7; }
    .stat-tile[data-tone="cyan"] { --tile-tone: #21c6d3; }
    .stat-tile[data-tone="green"] { --tile-tone: #20c98b; }
  `],
  standalone: true,
})
export class StatTile {
  @Input({ required: true }) label!: string;
  @Input({ required: true }) value!: string;
  @Input() caption = '';
  @Input() icon = '▣';
  @Input() tone = 'violet';
}
