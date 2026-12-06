import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: 'dashboard',
    title: 'Dashboard',
    loadComponent: () => import('./features/dashboard/dashboard.page').then((m) => m.DashboardPage),
  },
  {
    path: 'trends',
    title: 'Trends',
    loadComponent: () => import('./features/trends/trends.page').then((m) => m.TrendsPage),
  },
  {
    path: 'trends/:id',
    loadComponent: () => import('./features/trends/trend-detail.page').then((m) => m.TrendDetailPage),
  },
  {
    path: 'scrape',
    title: 'Scrape Status',
    loadComponent: () => import('./features/scrape/scrape.page').then((m) => m.ScrapePage),
  },
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: '**', redirectTo: 'dashboard' },
];
