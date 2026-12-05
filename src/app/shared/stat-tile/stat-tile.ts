import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-stat-tile',
  template: `
    <article class="stat-tile">
      <span class="stat-tile__label">{{ label }}</span>
      <span class="stat-tile__value">{{ value }}</span>
      @if (caption) {
        <span class="stat-tile__caption">{{ caption }}</span>
      }
    </article>
  `,
  styles: [],
  standalone: true,
})
export class StatTile {
  @Input({ required: true }) label!: string;
  @Input({ required: true }) value!: string;
  @Input() caption = '';
}
