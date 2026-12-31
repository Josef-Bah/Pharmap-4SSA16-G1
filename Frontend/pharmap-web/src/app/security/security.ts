import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { Auth } from '../auth/auth';

interface Check {
  label: string;
  method: string;
  url: string;
  body?: string;
  /** Statut attendu sans jeton. */
  anonymous: number;
  /** Statut attendu quand l'utilisateur a le droit : 400 ou 404, car la demande est volontairement invalide. */
  granted: number;
  allowed: () => boolean;
}

interface Result {
  anonymous: number;
  mine: number;
  expected: number;
  ok: boolean;
}

/** Montre le contenu du jeton et compare les droits réellement appliqués aux droits attendus. */
@Component({
  selector: 'app-security',
  imports: [DatePipe],
  templateUrl: './security.html',
  styleUrl: './security.css',
})
export class Security {
  protected readonly auth = inject(Auth);

  protected readonly checks: Check[] = [
    { label: 'Lister les pharmacies (public)', method: 'GET', url: '/api/pharmacies', anonymous: 200, granted: 200, allowed: () => true },
    { label: 'Créer une pharmacie', method: 'POST', url: '/api/pharmacies', body: '{}', anonymous: 401, granted: 400, allowed: () => this.auth.isAdmin() },
    { label: 'Retirer une garde de la pharmacie 1', method: 'DELETE', url: '/api/pharmacies/1/duties/0', anonymous: 401, granted: 404, allowed: () => this.auth.canManage(1) },
    { label: 'Retirer une garde de la pharmacie 2', method: 'DELETE', url: '/api/pharmacies/2/duties/0', anonymous: 401, granted: 404, allowed: () => this.auth.canManage(2) },
    { label: 'Supprimer une pharmacie', method: 'DELETE', url: '/api/pharmacies/0', anonymous: 401, granted: 404, allowed: () => this.auth.isAdmin() },
  ];
  protected readonly results = signal<Result[]>([]);
  protected readonly running = signal(false);
  protected readonly error = signal('');
  protected readonly passed = computed(() => this.results().filter((r) => r.ok).length);

  protected async start(): Promise<void> {
    this.results.set([]);
    this.error.set('');
    this.running.set(true);
    try {
      const token = await this.auth.token();
      if (!token) {
        this.error.set('Session expirée : reconnectez-vous.');
        return;
      }
      for (const check of this.checks) {
        const expected = check.allowed() ? check.granted : 403;
        const anonymous = await this.call(check);
        const mine = await this.call(check, token);
        const ok = anonymous === check.anonymous && mine === expected;
        this.results.update((all) => [...all, { anonymous, mine, expected, ok }]);
      }
    } catch {
      this.error.set('La Gateway est injoignable.');
    } finally {
      this.running.set(false);
    }
  }

  /** fetch et non HttpClient : l'intercepteur joindrait le jeton aux appels qui doivent s'en passer. */
  private async call({ method, url, body }: Check, token?: string): Promise<number> {
    const headers: Record<string, string> = {};
    if (body) {
      headers['Content-Type'] = 'application/json';
    }
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    return (await fetch(url, { method, headers, body })).status;
  }
}
