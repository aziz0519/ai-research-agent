import { Component, Input, Output, EventEmitter } from '@angular/core';

@Component({
  selector: 'app-error-state',
  template: `
    <section class="error-state" role="alert">
      @if (status !== null) {
        <span class="error-state__status">Error {{ status }}</span>
      }
      <p class="error-state__message">{{ message }}</p>
      <button
        class="error-state__retry"
        (click)="retry.emit()"
        type="button"
      >
        Retry
      </button>
    </section>
  `,
  styles: [],
  standalone: true,
})
export class ErrorState {
  @Input({ required: true }) message = '';
  @Input() status: number | null = null;
  @Output() retry = new EventEmitter<void>();
}