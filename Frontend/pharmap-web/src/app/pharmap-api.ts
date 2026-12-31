import { HttpClient, HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type StockLevel = 'OUT_OF_STOCK' | 'LOW' | 'AVAILABLE';

export const LEVEL_LABELS: Record<StockLevel, string> = {
  OUT_OF_STOCK: 'Rupture',
  LOW: 'Stock bas',
  AVAILABLE: 'Disponible',
};

export interface StockItem {
  id: number;
  pharmacyId: number;
  drugId: number;
  quantity: number;
  reservedQuantity: number;
  available: number;
  lowStockThreshold: number;
  level: StockLevel;
  lastUpdated: string;
}

export interface StockSummary {
  pharmacyId: number;
  references: number;
  totalUnits: number;
  reservedUnits: number;
  availableUnits: number;
  outOfStock: number;
  lowStock: number;
}

export interface Movement {
  id: number;
  type: string;
  quantity: number;
  reservationId: number | null;
  note: string | null;
  createdAt: string;
}

export interface Hold {
  reservationId: number;
  status: string;
  pharmacyId: number;
  drugId: number;
  quantity: number;
  expiresAt: string;
  replayed: boolean;
  availableAfter: number;
}

export interface Availability {
  requestedQuantity: number;
  availableQuantity: number;
  sufficient: boolean;
}

export interface PharmacyInput {
  name: string;
  address: string;
  city: string;
  phone?: string;
}

export interface Pharmacy extends PharmacyInput {
  id: number;
}

export interface DrugInput {
  brandName: string;
  dci: string;
  form: string;
  dosage: string;
  requiresPrescription: boolean;
  price: number;
}

export interface Drug extends DrugInput {
  id: number;
}

/**
 * Seul point d'accès aux microservices. Toutes les URL sont relatives (/api/...) :
 * nginx les transmet à l'API Gateway, jamais directement à un microservice.
 */
@Injectable({ providedIn: 'root' })
export class PharmapApi {
  private readonly http = inject(HttpClient);

  // --- stock-service ---
  stockOfPharmacy(pharmacyId: number, level: StockLevel | '' = ''): Observable<StockItem[]> {
    return this.http.get<StockItem[]>(`/api/stocks/pharmacy/${pharmacyId}`, { params: level ? { level } : {} });
  }

  summary(pharmacyId: number): Observable<StockSummary> {
    return this.http.get<StockSummary>(`/api/stocks/pharmacy/${pharmacyId}/summary`);
  }

  setStock(pharmacyId: number, drugId: number, quantity: number, lowStockThreshold: number): Observable<StockItem> {
    return this.http.put<StockItem>(`/api/stocks/${pharmacyId}/${drugId}`, { quantity, lowStockThreshold });
  }

  deleteStock(id: number): Observable<void> {
    return this.http.delete<void>(`/api/stocks/${id}`);
  }

  movements(id: number): Observable<Movement[]> {
    return this.http.get<Movement[]>(`/api/stocks/${id}/movements`, { params: { limit: 50 } });
  }

  whoHas(drugId: number, minQuantity: number): Observable<StockItem[]> {
    return this.http.get<StockItem[]>('/api/stocks', { params: { drugId, minQuantity } });
  }

  checkAvailability(pharmacyId: number, drugId: number, quantity: number): Observable<Availability> {
    return this.http.post<Availability>('/api/stocks/check-availability', { pharmacyId, drugId, quantity });
  }

  hold(reservationId: number, pharmacyId: number, drugId: number, quantity: number): Observable<Hold> {
    return this.http.post<Hold>('/api/stocks/hold', { reservationId, pharmacyId, drugId, quantity });
  }

  release(reservationId: number): Observable<Hold> {
    return this.http.post<Hold>('/api/stocks/release', { reservationId });
  }

  confirm(reservationId: number): Observable<Hold> {
    return this.http.post<Hold>('/api/stocks/confirm', { reservationId });
  }

  /** Réponse complète : l'en-tête X-Stock-Instance indique l'instance qui a répondu. */
  probeStock(drugId: number): Observable<HttpResponse<StockItem[]>> {
    return this.http.get<StockItem[]>('/api/stocks', { params: { drugId }, observe: 'response' });
  }

  // --- pharmacy-service et drug-catalog-service ---
  pharmacies(): Observable<Pharmacy[]> {
    return this.http.get<Pharmacy[]>('/api/pharmacies');
  }

  createPharmacy(input: PharmacyInput): Observable<Pharmacy> {
    return this.http.post<Pharmacy>('/api/pharmacies', input);
  }

  drugs(): Observable<Drug[]> {
    return this.http.get<Drug[]>('/api/drugs');
  }

  createDrug(input: DrugInput): Observable<Drug> {
    return this.http.post<Drug>('/api/drugs', input);
  }
}

/** Message lisible à partir d'une erreur HTTP (format ApiError de stock-service). */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error as { message?: string; details?: Record<string, unknown> } | null;
    if (error.status === 400 && body?.details) {
      return Object.values(body.details).join(', ');
    }
    if (error.status === 401) {
      return 'Connectez-vous pour effectuer cette action.';
    }
    if (error.status === 403) {
      return "Votre compte n'a pas le droit d'effectuer cette action.";
    }
    if (body?.message) {
      return body.message;
    }
    return error.status === 0
      ? 'API Gateway injoignable. Vérifiez que les conteneurs sont démarrés.'
      : `Erreur ${error.status} renvoyée par l'API Gateway.`;
  }
  return 'Une erreur inattendue est survenue.';
}
