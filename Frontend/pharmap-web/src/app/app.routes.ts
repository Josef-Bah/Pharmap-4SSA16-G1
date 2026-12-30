import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'pharmacies' },
  {
    path: 'pharmacies',
    loadComponent: () => import('./pharmacies/pharmacy-list').then((m) => m.PharmacyList),
  },
  {
    path: 'pharmacies/new',
    loadComponent: () => import('./pharmacies/pharmacy-form').then((m) => m.PharmacyForm),
  },
  {
    path: 'pharmacies/:id/edit',
    loadComponent: () => import('./pharmacies/pharmacy-form').then((m) => m.PharmacyForm),
  },
  {
    path: 'pharmacies/:id',
    loadComponent: () => import('./pharmacies/pharmacy-detail').then((m) => m.PharmacyDetail),
  },
  {
    path: 'load-balancing',
    loadComponent: () => import('./load-balancing/load-balancing').then((m) => m.LoadBalancing),
  },
  { path: '**', redirectTo: 'pharmacies' },
];
