import { Component, Input, Output, EventEmitter } from '@angular/core';

@Component({
  selector: 'app-pagination',
  template: `
    <nav class="pagination" aria-label="Pagination">
      <span class="pagination__info">
        @if (page >= totalPages && totalElements > 0) {
          No results on this page ({{ totalElements }} total)
        } @else {
          {{ start }}-{{ end }} of {{ totalElements }}
        }
      </span>
      <span class="pagination__pages">
        Page {{ page + 1 }} of {{ Math.max(1, totalPages) }}
      </span>
      <button
        class="pagination__btn"
        [disabled]="page <= 0 || totalPages === 0"
        (click)="emitPage(Math.min(page - 1, totalPages - 1))"
        aria-label="Previous page"
      >
        Previous
      </button>
      <button
        class="pagination__btn"
        [disabled]="page >= totalPages - 1 || totalPages === 0"
        (click)="emitPage(page + 1)"
        aria-label="Next page"
      >
        Next
      </button>
    </nav>
  `,
  styles: [],
  standalone: true,
})
export class Pagination {
  @Input({ required: true }) page = 0;
  @Input({ required: true }) size = 20;
  @Input({ required: true }) totalElements = 0;
  @Input({ required: true }) totalPages = 0;
  @Output() pageChange = new EventEmitter<number>();

  get start(): number {
    if (this.totalElements === 0) return 0;
    return this.page * this.size + 1;
  }

  get end(): number {
    return Math.min((this.page + 1) * this.size, this.totalElements);
  }

  emitPage(page: number): void {
    if (page >= 0 && page < this.totalPages) {
      this.pageChange.emit(page);
    }
  }

  protected Math = Math;
}