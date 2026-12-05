import { TestBed } from '@angular/core/testing';
import { Icon } from './icon';

describe('Icon', () => {
  it('renders an inline svg and hides it from assistive technology', () => {
    const fixture = TestBed.createComponent(Icon);
    fixture.componentRef.setInput('name', 'dashboard');
    fixture.detectChanges();
    const svg = fixture.nativeElement.querySelector('svg') as SVGElement;
    expect(svg).not.toBeNull();
    expect(svg.getAttribute('aria-hidden')).toBe('true');
    expect(svg.querySelectorAll('rect').length).toBe(4);
  });
});
