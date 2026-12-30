import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom, forkJoin } from 'rxjs';
import { Drug, Pharmacy, PharmapApi } from './pharmap-api';

/** Listes de pharmacies et de médicaments partagées par les pages. */
@Injectable({ providedIn: 'root' })
export class ReferenceData {
  private readonly api = inject(PharmapApi);

  readonly pharmacies = signal<Pharmacy[]>([]);
  readonly drugs = signal<Drug[]>([]);

  async load(): Promise<void> {
    const { pharmacies, drugs } = await firstValueFrom(
      forkJoin({ pharmacies: this.api.pharmacies(), drugs: this.api.drugs() }),
    );
    this.pharmacies.set(pharmacies);
    this.drugs.set(drugs);
  }

  pharmacyName(id: number): string {
    return this.pharmacies().find((p) => p.id === id)?.name ?? `Pharmacie ${id}`;
  }

  drugName(id: number): string {
    const drug = this.drugs().find((d) => d.id === id);
    return drug ? `${drug.brandName} ${drug.dosage}` : `Médicament ${id}`;
  }
}
