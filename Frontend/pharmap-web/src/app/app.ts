import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly links = [
    { path: '/stock', label: 'Stock' },
    { path: '/recherche', label: 'Recherche' },
    { path: '/reservations', label: 'Réservations' },
    { path: '/referentiels', label: 'Pharmacies et médicaments' },
    { path: '/load-balancing', label: 'Load balancing' },
  ];
}
