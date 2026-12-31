import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface OpeningHours {
  dayOfWeek: string;
  openTime: string;
  closeTime: string;
}

export interface Duty {
  id: number;
  startDate: string;
  endDate: string;
}

export interface PharmacyInput {
  name: string;
  address: string;
  city: string;
  latitude: number;
  longitude: number;
  phone: string | null;
  licenseNumber: string;
}

export interface Pharmacy extends PharmacyInput {
  id: number;
  distanceKm?: number;
  openingHours?: OpeningHours[];
}

/** Les URL sont relatives : nginx (ou `ng serve`) les transmet à l'API Gateway, jamais à un microservice. */
const BASE = '/api/pharmacies';

@Injectable({ providedIn: 'root' })
export class PharmacyApi {
  private readonly http = inject(HttpClient);

  list(city: string): Observable<Pharmacy[]> {
    return this.http.get<Pharmacy[]>(BASE, { params: city.trim() ? { city: city.trim() } : {} });
  }

  nearby(lat: number, lng: number, radius: number): Observable<Pharmacy[]> {
    return this.http.get<Pharmacy[]>(`${BASE}/nearby`, { params: { lat, lng, radius } });
  }

  onDuty(date: string): Observable<Pharmacy[]> {
    return this.http.get<Pharmacy[]>(`${BASE}/on-duty`, { params: date ? { date } : {} });
  }

  get(id: number): Observable<Pharmacy> {
    return this.http.get<Pharmacy>(`${BASE}/${id}`);
  }

  create(body: PharmacyInput): Observable<Pharmacy> {
    return this.http.post<Pharmacy>(BASE, body);
  }

  update(id: number, body: PharmacyInput): Observable<Pharmacy> {
    return this.http.put<Pharmacy>(`${BASE}/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${BASE}/${id}`);
  }

  duties(id: number): Observable<Duty[]> {
    return this.http.get<Duty[]>(`${BASE}/${id}/duties`);
  }

  addDuty(id: number, startDate: string, endDate: string): Observable<Duty> {
    return this.http.post<Duty>(`${BASE}/${id}/duties`, { startDate, endDate });
  }

  removeDuty(id: number, dutyId: number): Observable<void> {
    return this.http.delete<void>(`${BASE}/${id}/duties/${dutyId}`);
  }

  openingHours(id: number): Observable<OpeningHours[]> {
    return this.http.get<OpeningHours[]>(`${BASE}/${id}/opening-hours`);
  }

  replaceOpeningHours(id: number, openingHours: OpeningHours[]): Observable<OpeningHours[]> {
    return this.http.put<OpeningHours[]>(`${BASE}/${id}/opening-hours`, { openingHours });
  }
}

/** Message lisible à partir du format d'erreur commun { status, error, message }. */
export function errorMessage(error: HttpErrorResponse): string {
  if (error.status === 0 || error.status >= 502) {
    return 'Le service est indisponible. Réessayez dans quelques instants.';
  }
  if (error.status === 401) {
    return 'Connectez-vous pour effectuer cette action.';
  }
  if (error.status === 403) {
    return "Votre compte n'a pas le droit d'effectuer cette action.";
  }
  return error.error?.message ?? `Erreur HTTP ${error.status}`;
}
