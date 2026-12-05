import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-empty-state',
  template: `
    <section class="empty-state">
      <h2 class="empty-state__title">{{ title }}</h2>
      @if (message) {
        <p class="empty-state__message">{{ message }}</p>
      }
      <div class="empty-state__action">
        <ng-content></ng-content>
      </div>
    </section>
  `,
  styles: [],
  standalone: true,
})
export class EmptyState {
  @Input({ required: true }) title = '';
  @Input() message = '';
}