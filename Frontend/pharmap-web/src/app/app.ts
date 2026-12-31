import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';

interface TokenResponse {
  access_token: string;
}

interface Drug {
  id: number;
  brandName: string;
  dci: string;
  dosage: string;
  form: string;
  price: number;
  status: string;
}

interface Pharmacy {
  id: number;
  name: string;
  city: string;
  address: string;
  active: boolean;
}

interface Notification {
  id: string;
  title: string;
  message: string;
  createdAt: string;
}

@Component({
  imports: [CurrencyPipe, FormsModule],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  private readonly http = inject(HttpClient);

  protected readonly username = signal('pharmap-user');
  protected readonly password = signal('');
  protected readonly accessToken = signal<string | null>(null);
  protected readonly drugs = signal<Drug[]>([]);
  protected readonly pharmacies = signal<Pharmacy[]>([]);
  protected readonly notifications = signal<Notification[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');

  protected login(): void {
    this.loading.set(true);
    this.error.set('');

    const body = new URLSearchParams({
      client_id: 'pharmap-client',
      grant_type: 'password',
      username: this.username(),
      password: this.password(),
      scope: 'openid',
    });

    this.http
      .post<TokenResponse>('/auth/realms/pharmap/protocol/openid-connect/token', body.toString(), {
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      })
      .subscribe({
        next: (response) => {
          this.password.set('');
          this.accessToken.set(response.access_token);
          this.loadData(response.access_token);
        },
        error: () => {
          this.error.set('Connexion refusée. Vérifiez le compte Keycloak et réessayez.');
          this.loading.set(false);
        },
      });
  }

  protected logout(): void {
    this.accessToken.set(null);
    this.drugs.set([]);
    this.pharmacies.set([]);
    this.notifications.set([]);
    this.error.set('');
  }

  private loadData(token: string): void {
    const headers = new HttpHeaders({ Authorization: `Bearer ${token}` });
    forkJoin({
      drugs: this.http.get<Drug[]>('/api/drugs', { headers }),
      pharmacies: this.http.get<Pharmacy[]>('/api/pharmacies', { headers }),
      notifications: this.http.get<Notification[]>('/api/notifications/me', { headers }),
    }).subscribe({
      next: ({ drugs, pharmacies, notifications }) => {
        this.drugs.set(drugs);
        this.pharmacies.set(pharmacies);
        this.notifications.set(notifications);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Le jeton est obtenu, mais le chargement des API a échoué. Vérifiez les services et les rôles.');
        this.loading.set(false);
      },
    });
  }
}
