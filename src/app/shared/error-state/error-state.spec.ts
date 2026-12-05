import { TestBed } from '@angular/core/testing';
import { ErrorState } from './error-state';

describe('ErrorState', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ErrorState],
    });
  });

  it('renders the status and message and emits retry', () => {
    const fixture = TestBed.createComponent(ErrorState);
    fixture.componentRef.setInput('status', 500);
    fixture.componentRef.setInput('message', 'Stats are unavailable');
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('500');
    expect(text).toContain('Stats are unavailable');
    let retried = false;
    fixture.componentInstance.retry.subscribe(() => (retried = true));
    (fixture.nativeElement.querySelector('button') as HTMLButtonElement).click();
    expect(retried).toBe(true);
  });
});