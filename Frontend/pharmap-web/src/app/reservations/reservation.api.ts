import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface Reservation {
  id: number;
  pharmacyId: number;
  drugId: number;
  quantity: number;
  status: 'PENDING' | 'ACCEPTED' | 'PICKED_UP' | 'CANCELLED' | 'EXPIRED';
  expiresAt: string;
}

export type ReservationAction = 'accept' | 'pickup' | 'cancel';

/** reservation-service (Mehdi), à travers la Gateway. */
@Injectable({ providedIn: 'root' })
export class ReservationApi {
  private readonly http = inject(HttpClient);

  mine(): Observable<Reservation[]> {
    return this.http.get<Reservation[]>('/api/reservations/me');
  }

  ofPharmacy(pharmacyId: number): Observable<Reservation[]> {
    return this.http.get<Reservation[]>(`/api/reservations/pharmacy/${pharmacyId}`);
  }

  create(pharmacyId: number, drugId: number, quantity: number): Observable<Reservation> {
    return this.http.post<Reservation>('/api/reservations', { pharmacyId, drugId, quantity });
  }

  apply(id: number, action: ReservationAction): Observable<Reservation> {
    return this.http.patch<Reservation>(`/api/reservations/${id}/${action}`, null);
  }
}
