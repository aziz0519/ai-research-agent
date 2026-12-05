import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { PageHeader } from './page-header';

@Component({
  imports: [PageHeader],
  template: '<app-page-header title="Dashboard" subtitle="Live"><button>Refresh</button></app-page-header>',
})
class PageHeaderHost {}

describe('PageHeader', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [PageHeaderHost],
    });
  });

  it('renders the title, subtitle, and projected actions', () => {
    const fixture = TestBed.createComponent(PageHeaderHost);
    fixture.detectChanges();
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Dashboard');
    expect(text).toContain('Live');
    expect(fixture.nativeElement.querySelector('button')?.textContent).toContain('Refresh');
  });
});