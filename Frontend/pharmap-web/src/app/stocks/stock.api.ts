import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export type StockLevel = 'OUT_OF_STOCK' | 'LOW' | 'AVAILABLE';

export interface StockItem {
  id: number;
  pharmacyId: number;
  drugId: number;
  quantity: number;
  reservedQuantity: number;
  available: number;
  lowStockThreshold: number;
  level: StockLevel;
}

export interface StockSummary {
  references: number;
  availableUnits: number;
  reservedUnits: number;
  lowStock: number;
  outOfStock: number;
}

export interface Movement {
  id: number;
  type: string;
  quantity: number;
  reservationId: number | null;
  note: string | null;
  createdAt: string;
}

/** stock-service, à travers la Gateway. */
@Injectable({ providedIn: 'root' })
export class StockApi {
  private readonly http = inject(HttpClient);

  ofPharmacy(pharmacyId: number, level: StockLevel | ''): Observable<StockItem[]> {
    return this.http.get<StockItem[]>(`/api/stocks/pharmacy/${pharmacyId}`, { params: level ? { level } : {} });
  }

  summary(pharmacyId: number): Observable<StockSummary> {
    return this.http.get<StockSummary>(`/api/stocks/pharmacy/${pharmacyId}/summary`);
  }

  save(pharmacyId: number, drugId: number, quantity: number, lowStockThreshold: number): Observable<StockItem> {
    return this.http.put<StockItem>(`/api/stocks/${pharmacyId}/${drugId}`, { quantity, lowStockThreshold });
  }

  remove(id: number): Observable<void> {
    return this.http.delete<void>(`/api/stocks/${id}`);
  }

  movements(id: number): Observable<Movement[]> {
    return this.http.get<Movement[]>(`/api/stocks/${id}/movements`);
  }
}
