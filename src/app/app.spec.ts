import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

@Component({ template: '' })
class StubPage {}

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([{ path: 'trends', component: StubPage }])],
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

  it('marks the active route with aria-current', async () => {
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/trends');
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    const active = fixture.nativeElement.querySelector('nav a[aria-current="page"]') as HTMLAnchorElement;
    expect(active.getAttribute('href')).toBe('/trends');
  });

  it('defines the feature routes and titles', () => {
    expect(routes.map((route) => route.path)).toEqual([
      '',
      'dashboard',
      'trends',
      'trends/:id',
      'scrape',
      '**',
    ]);
    expect(routes.find((route) => route.path === 'dashboard')?.title).toBe('Dashboard | AI Research Agent');
    expect(routes.find((route) => route.path === 'trends')?.title).toBe('Trends | AI Research Agent');
    expect(routes.find((route) => route.path === 'trends/:id')?.title).toBe('Trend | AI Research Agent');
    expect(routes.find((route) => route.path === 'scrape')?.title).toBe('Scrape status | AI Research Agent');
  });
});
