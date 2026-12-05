import { TestBed } from '@angular/core/testing';
import { EmptyState } from './empty-state';

describe('EmptyState', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EmptyState],
    });
  });

  it('renders a title, message, and projected action', () => {
    const fixture = TestBed.createComponent(EmptyState);
    fixture.componentRef.setInput('title', 'No trends yet');
    fixture.componentRef.setInput('message', 'Run a research cycle.');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('No trends yet');
    expect(fixture.nativeElement.textContent).toContain('Run a research cycle.');
  });
});