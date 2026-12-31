import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'stock' },
  { path: 'stock', title: 'Pharmap | Stock', loadComponent: () => import('./pages/stock').then((m) => m.StockPage) },
  { path: 'recherche', title: 'Pharmap | Recherche', loadComponent: () => import('./pages/search').then((m) => m.SearchPage) },
  { path: 'reservations', title: 'Pharmap | Réservations', loadComponent: () => import('./pages/holds').then((m) => m.HoldsPage) },
  { path: 'referentiels', title: 'Pharmap | Référentiels', loadComponent: () => import('./pages/references').then((m) => m.ReferencesPage) },
  { path: 'load-balancing', title: 'Pharmap | Load balancing', loadComponent: () => import('./pages/load-balancing').then((m) => m.LoadBalancingPage) },
  { path: 'securite', title: 'Pharmap | Sécurité', loadComponent: () => import('./pages/security').then((m) => m.SecurityPage) },
  { path: '**', redirectTo: 'stock' }
];
