import { computed, Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';

interface User {
  name: string;
  roles: string[];
  /** Pharmacie gérée par un PHARMACIST (claim pharmacyId du jeton). */
  pharmacyId?: number;
}

const ROUTE_KEY = 'pharmap-route-apres-connexion';

/**
 * Session Keycloak de l'utilisateur (reprise du front de Manel Ouni, adaptée aux adresses /#/patient).
 * Le front ne voit jamais le mot de passe : il est saisi chez Keycloak.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly keycloak = new Keycloak({
    url: 'http://localhost:8180',
    realm: 'pharmap',
    clientId: 'pharmap-web',
  });
  private ready: Promise<void> = Promise.resolve();

  readonly user = signal<User | null>(null);
  readonly isAdmin = computed(() => this.user()?.roles.includes('ADMIN') ?? false);

  /**
   * Reprend la session existante. L'application ne l'attend que si elle revient de Keycloak, dont la réponse
   * est dans l'URL ; sinon les pages publiques s'affichent tout de suite, même si Keycloak est arrêté.
   */
  init(): Promise<void> | void {
    this.keycloak.onAuthSuccess = () => this.refreshUser();
    this.keycloak.onAuthRefreshSuccess = () => this.refreshUser();
    this.keycloak.onAuthLogout = () => this.refreshUser();
    this.ready = this.keycloak
      .init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        // réponse de Keycloak dans ?state=... : la partie après # est déjà utilisée par les routes Angular
        responseMode: 'query',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        silentCheckSsoFallback: false,
        checkLoginIframe: false,
        messageReceiveTimeout: 3000,
      })
      .then(
        () => this.refreshUser(),
        (error) => console.warn('Keycloak injoignable, navigation sans compte', error),
      );
    if (new URLSearchParams(location.search).has('state')) {
      return this.ready.then(() => this.restoreRoute());
    }
  }

  canManage(pharmacyId: number): boolean {
    const user = this.user();
    return this.isAdmin() || (!!user?.roles.includes('PHARMACIST') && user.pharmacyId === pharmacyId);
  }

  hasRole(role: string): boolean {
    return this.user()?.roles.includes(role) ?? false;
  }

  /** Une adresse de retour Keycloak ne peut pas contenir de # : la page demandée est gardée à part. */
  async login(route = location.hash.slice(1) || '/'): Promise<void> {
    await this.ready;
    sessionStorage.setItem(ROUTE_KEY, route);
    await this.keycloak.login({ redirectUri: location.origin + '/' });
  }

  private restoreRoute(): void {
    const route = sessionStorage.getItem(ROUTE_KEY);
    sessionStorage.removeItem(ROUTE_KEY);
    if (route) {
      history.replaceState(null, '', '/#' + route);
    }
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: location.origin + '/' });
  }

  /** Jeton encore valable au moins 30 s, renouvelé si besoin ; undefined sans session. */
  async token(): Promise<string | undefined> {
    if (!this.keycloak.authenticated) {
      return undefined;
    }
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.keycloak.clearToken(); // session expirée côté Keycloak
    }
    return this.keycloak.token;
  }

  async isAuthenticated(): Promise<boolean> {
    await this.ready;
    return this.user() !== null;
  }

  private refreshUser(): void {
    const claims = this.keycloak.authenticated ? this.keycloak.tokenParsed : undefined;
    this.user.set(
      claims
        ? {
            name: claims['name'] ?? claims['preferred_username'],
            roles: claims.realm_access?.roles ?? [],
            pharmacyId: claims['pharmacyId'],
          }
        : null,
    );
  }
}
