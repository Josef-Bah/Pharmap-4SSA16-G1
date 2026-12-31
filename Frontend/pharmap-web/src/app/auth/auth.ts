import { Injectable, computed, signal } from '@angular/core';
import Keycloak, { KeycloakTokenParsed } from 'keycloak-js';

const KEYCLOAK = { url: 'http://localhost:8180', realm: 'pharmap', clientId: 'pharmap-web' };

/**
 * Session de l'utilisateur. La connexion se fait sur la page de Keycloak (Authorization Code + PKCE) :
 * l'application ne voit jamais le mot de passe, seulement le jeton.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly keycloak = new Keycloak(KEYCLOAK);

  /** Contenu du jeton d'accès ; null si personne n'est connecté. */
  readonly claims = signal<KeycloakTokenParsed | null>(null);

  readonly roles = computed(() => (this.claims()?.realm_access?.roles ?? []).filter((r) => r === r.toUpperCase()));
  readonly name = computed(() => String(this.claims()?.['name'] ?? this.claims()?.['preferred_username'] ?? ''));
  readonly isAdmin = computed(() => this.roles().includes('ADMIN'));
  /** Pharmacie du pharmacien connecté (claim pharmacyId). */
  readonly ownPharmacyId = computed(() =>
    this.roles().includes('PHARMACIST') ? ((this.claims()?.['pharmacyId'] as number | undefined) ?? null) : null,
  );

  /** Reprend une session déjà ouverte. L'application démarre même si Keycloak est arrêté. */
  async init(): Promise<void> {
    this.keycloak.onAuthRefreshSuccess = () => this.readToken();
    this.keycloak.onAuthLogout = () => this.readToken();
    try {
      await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        silentCheckSsoFallback: false,
        checkLoginIframe: false,
        messageReceiveTimeout: 3000,
      });
    } catch (error) {
      console.warn('Keycloak ne répond pas : seules les pages publiques sont utilisables', error);
    }
    this.readToken();
  }

  login(): Promise<void> {
    return this.keycloak.login({ redirectUri: location.href });
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: `${location.origin}/` });
  }

  /** Jeton valable encore au moins 30 secondes, renouvelé si besoin ; undefined sans session. */
  async token(): Promise<string | undefined> {
    if (!this.keycloak.authenticated) return undefined;
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.keycloak.clearToken(); // session fermée côté Keycloak
    }
    return this.keycloak.token;
  }

  private readToken(): void {
    this.claims.set(this.keycloak.authenticated ? (this.keycloak.tokenParsed ?? null) : null);
  }
}
