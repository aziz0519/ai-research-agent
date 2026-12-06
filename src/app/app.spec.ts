import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

@Component({ template: '' })
class StubPage {}

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  it('renders three primary navigation links', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const links = fixture.nativeElement.querySelectorAll('nav a') as NodeListOf<HTMLAnchorElement>;
    expect(links.length).toBe(3);
    expect(Array.from(links).map((link) => link.textContent?.trim())).toEqual([
      'Dashboard',
      'Trends',
      'Scrape status',
    ]);
    expect(Array.from(links).map((link) => link.getAttribute('href'))).toEqual([
      '/dashboard',
      '/trends',
      '/scrape',
    ]);
  });

  it('starts with a skip link that targets the main content', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const firstLink = fixture.nativeElement.querySelector('a') as HTMLAnchorElement;
    expect(firstLink.textContent).toContain('Skip to content');
    expect(firstLink.getAttribute('href')).toBe('#main');
    expect(fixture.nativeElement.querySelector('main#main')).not.toBeNull();
  });

  it('renders the shared navigation and route outlet', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.brand')?.textContent).toContain('AI Research');
    expect(compiled.querySelectorAll('.sidebar__nav a')).toHaveLength(3);
    expect(compiled.querySelector('router-outlet')).not.toBeNull();
  });
});
