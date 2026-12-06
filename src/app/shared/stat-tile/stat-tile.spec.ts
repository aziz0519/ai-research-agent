import { TestBed } from '@angular/core/testing';
import { StatTile } from './stat-tile';

describe('StatTile', () => {
  it('renders a label, value, and optional caption', () => {
    const fixture = TestBed.createComponent(StatTile);
    fixture.componentRef.setInput('label', 'Posts scraped');
    fixture.componentRef.setInput('value', '1,234');
    fixture.componentRef.setInput('caption', 'All platforms');
    fixture.componentRef.setInput('icon', '▤');
    fixture.componentRef.setInput('tone', 'green');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Posts scraped');
    expect(fixture.nativeElement.textContent).toContain('1,234');
    expect(fixture.nativeElement.textContent).toContain('All platforms');
    expect(fixture.nativeElement.querySelector('.stat-tile').getAttribute('data-tone')).toBe('green');
    expect(fixture.nativeElement.querySelector('.stat-tile__icon').textContent).toContain('▤');
  });
});
