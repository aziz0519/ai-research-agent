import { Component, Input } from '@angular/core';
import { formatPlatform } from '../../core/format/format';
import { Platform } from '../../core/api/api.models';

@Component({
  selector: 'app-platform-badge',
  template: `
    <span class="platform-badge"
      [attr.data-platform]="(platform === null || platform === undefined) ? 'none' : platform"
    >
      <span aria-hidden="true" class="dot"></span>
      {{ formatPlatformFn(platform) }}
    </span>
  `,
  styles: [],
  standalone: true,
})
export class PlatformBadge {
  @Input({ required: true }) platform!: Platform | null;

  formatPlatformFn = formatPlatform;
}
