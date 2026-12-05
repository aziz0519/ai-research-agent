import { Component, inject } from '@angular/core';
import { RunCycleService } from '../run-cycle/run-cycle.service';
import { PlatformBadge } from '../../shared/platform-badge/platform-badge';
import { formatPlatform } from '../../core/format/format';
import { PLATFORMS } from '../../core/api/api.models';
import { PLATFORM_LABELS } from '../../core/format/format';

@Component({
  selector: 'app-run-cycle-panel',
  imports: [PlatformBadge],
  template: `
    @if (runCycle.running()) {
      <section class="run-cycle-panel" role="status" aria-live="polite">
        <p>Scraping and analyzing. This can take a minute.</p>
        <p>{{ runCycle.elapsedSeconds() }}s</p>
      </section>
    } @else if (runCycle.error()) {
      <section class="run-cycle-panel" role="alert">
        <p>{{ runCycle.error() }}</p>
        <button class="run-cycle-panel__retry" (click)="runCycle.start()" type="button">Retry</button>
      </section>
    } @else if (runCycle.result()) {
      <section class="run-cycle-panel">
        <h3>Research cycle complete</h3>
        <div class="run-cycle-panel__results">
          @for (platform of PLATFORMS; track platform) {
            <div class="run-cycle-panel__row">
              <app-platform-badge [platform]="platform"></app-platform-badge>
              <span>{{ runCycle.result()?.scrapeResults?.[platform] ?? 0 }}</span>
            </div>
          }
          <div class="run-cycle-panel__summary">
            {{ runCycle.result()?.analyzedPosts ?? 0 }} posts analyzed
            @if (runCycle.result()?.analysisId !== null && runCycle.result()?.analysisId !== undefined) {
              <span>Analysis #{{ runCycle.result()?.analysisId }}</span>
            }
          </div>
          @if ((runCycle.result()?.analyzedPosts ?? 0) === 0) {
            <p class="run-cycle-panel__zero">No new posts were found.</p>
          }
        </div>
      </section>
    }
  `,
  styles: [],
  standalone: true,
})
export class RunCyclePanel {
  runCycle = inject(RunCycleService);
  protected PLATFORMS = PLATFORMS;
  protected formatPlatform = formatPlatform;
}