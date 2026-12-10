import { HttpClient, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Availability, CreatePrescriptionRequest, Drug, GenericsReport, Pharmacy, Prescription,
  PrescriptionStatus, Quote,
} from './models';

/**
 * Tous les appels passent par l'API Gateway (chemins relatifs /api/...) :
 * en développement, proxy.conf.js redirige /api vers la gateway (port 8080 ou celui de GATEWAY_URL).
 * Le front ne connaît aucun port de microservice.
 */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  /** Identifiant du patient envoyé dans l'en-tête X-Patient-Id (remplacé par le token Keycloak plus tard). */
  private patientHeaders(patientId: string) {
    return { headers: new HttpHeaders({ 'X-Patient-Id': patientId }) };
  }

  pharmacies(): Observable<Pharmacy[]> {
    return this.http.get<Pharmacy[]>('/api/pharmacies');
  }

  drugs(): Observable<Drug[]> {
    return this.http.get<Drug[]>('/api/drugs');
  }

  myPrescriptions(patientId: string): Observable<Prescription[]> {
    return this.http.get<Prescription[]>('/api/prescriptions/me', this.patientHeaders(patientId));
  }

  deposit(patientId: string, body: CreatePrescriptionRequest): Observable<Prescription> {
    return this.http.post<Prescription>('/api/prescriptions', body, this.patientHeaders(patientId));
  }

  withdraw(patientId: string, id: number): Observable<void> {
    return this.http.delete<void>(`/api/prescriptions/${id}`, this.patientHeaders(patientId));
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

  quote(patientId: string, id: number): Observable<Quote> {
    return this.http.get<Quote>(`/api/prescriptions/${id}/quote`, this.patientHeaders(patientId));
  }

  generics(patientId: string, id: number): Observable<GenericsReport> {
    return this.http.get<GenericsReport>(`/api/prescriptions/${id}/generics`, this.patientHeaders(patientId));
  }

  availability(patientId: string, id: number): Observable<Availability> {
    return this.http.get<Availability>(`/api/prescriptions/${id}/availability`, this.patientHeaders(patientId));
  }
}

/** Message lisible à partir d'une erreur HTTP (format ApiError du backend, ou fallback de la gateway). */
export function errorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { message?: string; details?: Record<string, unknown> } | null;
    if (err.status === 0) {
      return 'Gateway injoignable : lancez 1-DEMARRER.bat puis réessayez.';
    }
    const details = body?.details ? ' ' + Object.values(body.details).join(' ; ') : '';
    return `${err.status} : ${body?.message ?? err.statusText}${details}`;
  }
  return String(err);
}
