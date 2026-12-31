import { DatePipe } from '@angular/common';
import { HttpClient, HttpContext, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Auth } from '../auth/auth';
import { WITHOUT_TOKEN } from '../auth/token.interceptor';

interface Check {
  label: string;
  method: string;
  url: string;
  body?: unknown;
  /** Codes attendus si l'accès est accordé. */
  granted: number[];
  allowed: (auth: Auth) => boolean;
  public?: boolean;
}

/** Aucun de ces appels ne modifie de données : l'article 0 n'existe pas et le corps du PUT est invalide. */
const CHECKS: Check[] = [
  { label: 'Vérifier une quantité (public)', method: 'POST', url: '/api/stocks/check-availability', body: {}, granted: [400], allowed: () => true, public: true },
  { label: 'Stock de la pharmacie 1', method: 'GET', url: '/api/stocks/pharmacy/1/summary', granted: [200], allowed: (a) => a.isAdmin() || a.ownPharmacyId() === 1 },
  { label: 'Stock de la pharmacie 2', method: 'GET', url: '/api/stocks/pharmacy/2/summary', granted: [200], allowed: (a) => a.isAdmin() || a.ownPharmacyId() === 2 },
  { label: 'Modifier un stock', method: 'PUT', url: '/api/stocks/1/1', body: {}, granted: [400], allowed: (a) => a.isAdmin() || a.roles().includes('PHARMACIST') },
  { label: 'Supprimer un article', method: 'DELETE', url: '/api/stocks/0', granted: [404], allowed: (a) => a.isAdmin() },
];

interface Result {
  check: Check;
  without: number;
  withToken: number | null;
  expected: number[];
  ok: boolean;
}

@Component({
  selector: 'app-security-page',
  imports: [DatePipe],
  template: `
    <h2>Sécurité</h2>
    <p class="lead">Contenu du jeton Keycloak et vérification des droits à travers l'API Gateway.</p>

    <section class="card">
      <h3>Jeton de l'utilisateur</h3>
      @if (auth.claims(); as c) {
        <dl>
          <dt>Utilisateur</dt><dd>{{ c['preferred_username'] }}</dd>
          <dt>Rôles (realm_access.roles)</dt><dd>{{ auth.roles().join(', ') }}</dd>
          <dt>Pharmacie (pharmacyId)</dt><dd>{{ c['pharmacyId'] ?? 'aucune' }}</dd>
          <dt>Émetteur (iss)</dt><dd>{{ c.iss }}</dd>
          <dt>Expiration (exp)</dt><dd>{{ (c.exp ?? 0) * 1000 | date: 'HH:mm:ss' }}</dd>
        </dl>
      } @else {
        <p class="empty">Personne n'est connecté : seule la colonne « Sans jeton » sera testée.</p>
      }
    </section>

    <section class="card">
      <div class="row">
        <h3>Test des droits</h3>
        <button type="button" [disabled]="running()" (click)="run()">Lancer les tests</button>
      </div>
      @if (results().length > 0) {
        <div class="scroll"><table>
          <thead><tr><th>Appel</th><th class="num">Sans jeton</th><th class="num">Avec mon jeton</th><th class="num">Attendu</th><th>Résultat</th></tr></thead>
          <tbody>
            @for (r of results(); track r.check.label) {
              <tr>
                <td>{{ r.check.label }}<br><code>{{ r.check.method }} {{ r.check.url }}</code></td>
                <td class="num">{{ r.without }}</td>
                <td class="num">{{ r.withToken ?? '' }}</td>
                <td class="num">{{ r.expected.join(' puis ') }}</td>
                <td><span class="tag" [class.AVAILABLE]="r.ok" [class.OUT_OF_STOCK]="!r.ok">{{ r.ok ? 'Conforme' : 'Non conforme' }}</span></td>
              </tr>
            }
          </tbody>
        </table></div>
        <p class="empty">{{ passed() }} test(s) conforme(s) sur {{ results().length }}. 401 : non connecté. 403 : rôle insuffisant.
          400 et 404 : accès accordé, mais demande volontairement invalide pour ne rien modifier.</p>
      }
    </section>
  `,
  styles: `
    dl { display: grid; grid-template-columns: max-content 1fr; gap: 6px 20px; margin: 0; }
    dt { color: var(--muted); }
    dd { margin: 0; overflow-wrap: anywhere; }
    code { font-size: .8rem; color: var(--muted); }
    .row { justify-content: space-between; align-items: center; }
    .row h3 { margin: 0; }
    .scroll { margin-bottom: 12px; }
  `,
})
export class SecurityPage {
  private readonly http = inject(HttpClient);
  protected readonly auth = inject(Auth);

  protected readonly running = signal(false);
  protected readonly results = signal<Result[]>([]);
  protected readonly passed = computed(() => this.results().filter((r) => r.ok).length);

  protected async run(): Promise<void> {
    this.running.set(true);
    this.results.set([]);
    const connected = this.auth.claims() !== null;
    for (const check of CHECKS) {
      const without = await this.status(check, true);
      const withToken = connected ? await this.status(check, false) : null;
      const expectedWithout = check.public ? check.granted : [401];
      const expectedWith = check.allowed(this.auth) ? check.granted : [403];
      const ok = expectedWithout.includes(without) && (withToken === null || expectedWith.includes(withToken));
      const expected = [expectedWithout[0], ...(connected ? [expectedWith[0]] : [])];
      this.results.update((list) => [...list, { check, without, withToken, expected, ok }]);
    }
    this.running.set(false);
  }

  private async status(check: Check, withoutToken: boolean): Promise<number> {
    try {
      const response = await firstValueFrom(
        this.http.request(check.method, check.url, {
          body: check.body,
          observe: 'response',
          context: new HttpContext().set(WITHOUT_TOKEN, withoutToken),
        }),
      );
      return response.status;
    } catch (error) {
      return error instanceof HttpErrorResponse ? error.status : 0;
    }
  }
}
