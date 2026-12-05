import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: 'trends/:id',
    loadComponent: () => import('./features/trends/trend-detail.page').then((m) => m.TrendDetailPage),
  },
  {
    path: 'scrape',
    loadComponent: () => import('./features/scrape/scrape.page').then((m) => m.ScrapePage),
  },
];
