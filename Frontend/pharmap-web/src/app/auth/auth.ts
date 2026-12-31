import { computed, Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';

interface User {
  name: string;
  roles: string[];
  /** Pharmacie gérée par un PHARMACIST (claim pharmacyId du jeton). */
  pharmacyId?: number;
  username?: string;
  issuer?: string;
  expiresAt?: Date;
}

/** Session Keycloak de l'utilisateur. Le front ne voit jamais le mot de passe : il est saisi chez Keycloak. */
@Injectable({ providedIn: 'root' })
export class Auth {
  private keycloak?: Keycloak;
  private ready: Promise<void> = Promise.resolve();

  readonly user = signal<User | null>(null);
  readonly isAdmin = computed(() => this.user()?.roles.includes('ADMIN') ?? false);

  /**
   * Reprend la session existante. L'application ne l'attend que si elle revient de Keycloak, dont la réponse
   * est dans l'URL ; sinon les pages publiques s'affichent tout de suite, même si Keycloak est arrêté.
   */
  init(): Promise<void> | void {
    this.ready = this.connect().then(
      () => this.refreshUser(),
      (error) => console.warn('Keycloak injoignable, navigation sans compte', error),
    );
    if (location.hash.includes('state=')) {
      return this.ready;
    }
  }

  canManage(pharmacyId: number): boolean {
    const user = this.user();
    return this.isAdmin() || (!!user?.roles.includes('PHARMACIST') && user.pharmacyId === pharmacyId);
  }

  async login(path = location.pathname + location.search): Promise<void> {
    await this.ready;
    await this.keycloak?.login({ redirectUri: location.origin + path });
  }

  async logout(): Promise<void> {
    await this.keycloak?.logout({ redirectUri: location.origin });
  }

  /** Jeton encore valable au moins 30 s, renouvelé si besoin ; undefined sans session. */
  async token(): Promise<string | undefined> {
    if (!this.keycloak?.authenticated) {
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

  private async connect(): Promise<void> {
    const { keycloakUrl } = await (await fetch('/config.json')).json();
    this.keycloak = new Keycloak({ url: keycloakUrl, realm: 'pharmap', clientId: 'pharmap-web' });
    this.keycloak.onAuthRefreshSuccess = () => this.refreshUser();
    this.keycloak.onAuthLogout = () => this.refreshUser();
    await this.keycloak.init({
      onLoad: 'check-sso',
      pkceMethod: 'S256',
      silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
      silentCheckSsoFallback: false,
      checkLoginIframe: false,
      messageReceiveTimeout: 3000,
    });
  }

  private refreshUser(): void {
    const claims = this.keycloak?.authenticated ? this.keycloak.tokenParsed : undefined;
    this.user.set(
      claims
        ? {
            name: claims['name'] ?? claims['preferred_username'],
            roles: claims.realm_access?.roles ?? [],
            pharmacyId: claims['pharmacyId'],
            username: claims['preferred_username'],
            issuer: claims.iss,
            expiresAt: claims.exp ? new Date(claims.exp * 1000) : undefined,
          }
        : null,
    );
  }
}
