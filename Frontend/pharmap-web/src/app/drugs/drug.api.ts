import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface DrugInput {
  brandName: string;
  dci: string;
  form: string;
  dosage: string;
  laboratory: string;
  requiresPrescription: boolean;
  price: number;
}

export interface Drug extends DrugInput {
  id: number;
}

/** Stock d'un médicament dans une pharmacie. */
export interface Stock {
  pharmacyId: number;
  drugId: number;
  available: number;
}

/** drug-catalog-service (Youssef) et stock-service (Rayen), à travers la Gateway. */
@Injectable({ providedIn: 'root' })
export class DrugApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Drug[]> {
    return this.http.get<Drug[]>('/api/drugs');
  }

  create(drug: DrugInput): Observable<Drug> {
    return this.http.post<Drug>('/api/drugs', drug);
  }

  stocks(drugId: number): Observable<Stock[]> {
    return this.http.get<Stock[]>('/api/stocks', { params: { drugId } });
  }

  setStock(pharmacyId: number, drugId: number, quantity: number): Observable<Stock> {
    return this.http.put<Stock>(`/api/stocks/${pharmacyId}/${drugId}`, { quantity });
  }
}
