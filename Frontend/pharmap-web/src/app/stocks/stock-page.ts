import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin, Observable } from 'rxjs';
import { Auth } from '../auth/auth';
import { Drug, DrugApi } from '../drugs/drug.api';
import { errorMessage, Pharmacy, PharmacyApi } from '../pharmacies/pharmacy.api';
import { Movement, StockApi, StockItem, StockLevel, StockSummary } from './stock.api';

/** Tableau de bord du stock : le pharmacien voit sa pharmacie, l'administrateur les voit toutes. */
@Component({
  selector: 'app-stock-page',
  imports: [FormsModule, DatePipe],
  templateUrl: './stock-page.html',
})
export class StockPage {
  private readonly api = inject(StockApi);
  protected readonly auth = inject(Auth);

  protected readonly labels: Record<StockLevel, string> = {
    AVAILABLE: 'Disponible', LOW: 'Stock bas', OUT_OF_STOCK: 'Rupture',
  };

  private readonly allPharmacies = signal<Pharmacy[]>([]);
  protected readonly drugs = signal<Drug[]>([]);
  protected readonly items = signal<StockItem[]>([]);
  protected readonly summary = signal<StockSummary | null>(null);
  protected readonly history = signal<{ item: StockItem; movements: Movement[] } | null>(null);
  protected readonly error = signal('');
  protected readonly done = signal('');

  /** Confort d'affichage : le contrôle réel est fait par stock-service (403). */
  protected readonly pharmacies = computed(() => this.allPharmacies().filter((p) => this.auth.canManage(p.id)));

  protected pharmacyId: number | null = null;
  protected level: StockLevel | '' = '';
  protected drugId: number | null = null;
  protected quantity = 20;
  protected threshold = 5;

  constructor() {
    forkJoin({ pharmacies: inject(PharmacyApi).list(''), drugs: inject(DrugApi).list() }).subscribe({
      next: ({ pharmacies, drugs }) => {
        this.allPharmacies.set(pharmacies);
        this.drugs.set(drugs);
        this.pharmacyId = this.pharmacies()[0]?.id ?? null;
        this.drugId = drugs[0]?.id ?? null;
        this.refresh();
      },
      error: (e) => this.fail(e),
    });
  }

  protected drugName(id: number): string {
    const drug = this.drugs().find((d) => d.id === id);
    return drug ? `${drug.brandName} ${drug.dosage}` : `Médicament n° ${id}`;
  }

  protected refresh(): void {
    if (this.pharmacyId === null) {
      return;
    }
    this.history.set(null);
    forkJoin({
      items: this.api.ofPharmacy(this.pharmacyId, this.level),
      summary: this.api.summary(this.pharmacyId),
    }).subscribe({
      next: ({ items, summary }) => {
        this.items.set(items);
        this.summary.set(summary);
      },
      error: (e) => this.fail(e),
    });
  }

  protected edit(item: StockItem): void {
    this.drugId = item.drugId;
    this.quantity = item.quantity;
    this.threshold = item.lowStockThreshold;
  }

  protected save(): void {
    if (this.pharmacyId !== null && this.drugId !== null) {
      this.run(this.api.save(this.pharmacyId, this.drugId, this.quantity, this.threshold), 'Stock enregistré.');
    }
  }

  protected remove(item: StockItem): void {
    this.run(this.api.remove(item.id), 'Article supprimé.');
  }

  protected showHistory(item: StockItem): void {
    this.api.movements(item.id).subscribe({
      next: (movements) => this.history.set({ item, movements }),
      error: (e) => this.fail(e),
    });
  }

  private run(action: Observable<unknown>, success: string): void {
    this.error.set('');
    this.done.set('');
    action.subscribe({
      next: () => {
        this.done.set(success);
        this.refresh();
      },
      error: (e) => this.fail(e),
    });
  }

  private fail(e: HttpErrorResponse): void {
    this.error.set(errorMessage(e));
  }
}
