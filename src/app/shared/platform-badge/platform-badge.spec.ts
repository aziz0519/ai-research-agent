import { TestBed } from '@angular/core/testing';
import { PlatformBadge } from './platform-badge';

describe('PlatformBadge', () => {
  it('renders the platform label and tone', () => {
    const fixture = TestBed.createComponent(PlatformBadge);
    fixture.componentRef.setInput('platform', 'HACKERNEWS');
    fixture.detectChanges();
    const badge = fixture.nativeElement.querySelector('.platform-badge') as HTMLElement;
    expect(badge.textContent).toContain('Hacker News');
    expect(badge.getAttribute('data-platform')).toBe('HACKERNEWS');
  });

  it('renders Unknown with the none tone for a null platform', () => {
    const fixture = TestBed.createComponent(PlatformBadge);
    fixture.detectChanges();
    const badge = fixture.nativeElement.querySelector('.platform-badge') as HTMLElement;
    expect(badge.textContent).toContain('Unknown');
    expect(badge.getAttribute('data-platform')).toBe('none');
  });
});
