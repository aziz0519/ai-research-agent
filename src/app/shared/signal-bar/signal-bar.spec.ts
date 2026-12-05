import { TestBed } from '@angular/core/testing';
import { SignalBar } from './signal-bar';

describe('SignalBar', () => {
  it('rounds the visible percentage and bar width', () => {
    const fixture = TestBed.createComponent(SignalBar);
    fixture.componentRef.setInput('percent', 91.6);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('92%');
    const fill = fixture.nativeElement.querySelector('.signal-bar__fill') as HTMLElement;
    expect(fill.style.width).toBe('92%');
  });

  it('clamps values into 0 to 100', () => {
    const fixture = TestBed.createComponent(SignalBar);
    fixture.componentRef.setInput('percent', 150);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('100%');
    fixture.componentRef.setInput('percent', -5);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('0%');
  });
});
