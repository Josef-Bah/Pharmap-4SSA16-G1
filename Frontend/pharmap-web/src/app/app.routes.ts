import { Routes } from '@angular/router';
import { loginGuard } from './auth/auth.http';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'pharmacies' },
  {
    path: 'pharmacies',
    loadComponent: () => import('./pharmacies/pharmacy-list').then((m) => m.PharmacyList),
  },
  {
    path: 'pharmacies/new',
    canActivate: [loginGuard],
    loadComponent: () => import('./pharmacies/pharmacy-form').then((m) => m.PharmacyForm),
  },
  {
    path: 'pharmacies/:id/edit',
    canActivate: [loginGuard],
    loadComponent: () => import('./pharmacies/pharmacy-form').then((m) => m.PharmacyForm),
  },
  {
    path: 'pharmacies/:id',
    loadComponent: () => import('./pharmacies/pharmacy-detail').then((m) => m.PharmacyDetail),
  },
  {
    path: 'medicaments',
    loadComponent: () => import('./drugs/drug-list').then((m) => m.DrugList),
  },
  {
    path: 'stock',
    canActivate: [loginGuard],
    loadComponent: () => import('./stocks/stock-page').then((m) => m.StockPage),
  },
  {
    path: 'reservations',
    canActivate: [loginGuard],
    loadComponent: () => import('./reservations/reservation-list').then((m) => m.ReservationList),
  },
  {
    path: 'notifications',
    canActivate: [loginGuard],
    loadComponent: () => import('./notifications/notification-list').then((m) => m.NotificationList),
  },
  {
    path: 'load-balancing',
    loadComponent: () => import('./load-balancing/load-balancing').then((m) => m.LoadBalancing),
  },
  {
    path: 'securite',
    loadComponent: () => import('./security/security').then((m) => m.Security),
  },
  { path: '**', redirectTo: 'pharmacies' },
];
