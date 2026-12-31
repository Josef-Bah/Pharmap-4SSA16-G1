import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Availability, CreatePrescriptionRequest, Drug, GenericsReport, Pharmacy, Prescription,
  PrescriptionStatus, Quote,
} from './models';

/**
 * Tous les appels passent par l'API Gateway (chemins relatifs /api/...) :
 * en développement, proxy.conf.js redirige /api vers la gateway (port 8080 ou celui de GATEWAY_URL).
 * Le front ne connaît aucun port de microservice. Le jeton Keycloak est ajouté par tokenInterceptor :
 * le backend y lit l'identité du patient, le front n'envoie donc jamais d'identifiant.
 */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  pharmacies(): Observable<Pharmacy[]> {
    return this.http.get<Pharmacy[]>('/api/pharmacies');
  }

  drugs(): Observable<Drug[]> {
    return this.http.get<Drug[]>('/api/drugs');
  }

  myPrescriptions(): Observable<Prescription[]> {
    return this.http.get<Prescription[]>('/api/prescriptions/me');
  }

  deposit(body: CreatePrescriptionRequest): Observable<Prescription> {
    return this.http.post<Prescription>('/api/prescriptions', body);
  }

  withdraw(id: number): Observable<void> {
    return this.http.delete<void>(`/api/prescriptions/${id}`);
  }

  received(pharmacyId: number, status?: PrescriptionStatus | ''): Observable<Prescription[]> {
    const query = status ? `?status=${status}` : '';
    return this.http.get<Prescription[]>(`/api/prescriptions/pharmacy/${pharmacyId}${query}`);
  }

  validate(id: number): Observable<Prescription> {
    return this.http.patch<Prescription>(`/api/prescriptions/${id}/validate`, {});
  }

  reject(id: number, reason: string): Observable<Prescription> {
    return this.http.patch<Prescription>(`/api/prescriptions/${id}/reject`, { reason });
  }

  quote(id: number): Observable<Quote> {
    return this.http.get<Quote>(`/api/prescriptions/${id}/quote`);
  }

  generics(id: number): Observable<GenericsReport> {
    return this.http.get<GenericsReport>(`/api/prescriptions/${id}/generics`);
  }

  availability(id: number): Observable<Availability> {
    return this.http.get<Availability>(`/api/prescriptions/${id}/availability`);
  }
}

/** Message lisible à partir d'une erreur HTTP (format ApiError du backend, ou fallback de la gateway). */
export function errorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { message?: string; details?: Record<string, unknown> } | null;
    if (err.status === 0) {
      return 'Gateway injoignable : lancez l\'application (docker compose up) puis réessayez.';
    }
    if (err.status === 401) {
      return '401 : connectez-vous pour continuer.';
    }
    const details = body?.details ? ' ' + Object.values(body.details).join(' ; ') : '';
    return `${err.status} : ${body?.message ?? err.statusText}${details}`;
  }
  return String(err);
}
