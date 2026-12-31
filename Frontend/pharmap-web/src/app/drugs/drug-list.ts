import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { Auth } from '../auth/auth';
import { NotificationApi } from '../notifications/notification.api';
import { errorMessage, Pharmacy, PharmacyApi } from '../pharmacies/pharmacy.api';
import { ReservationApi } from '../reservations/reservation.api';
import { Drug, DrugApi, DrugInput, Stock } from './drug.api';

const EMPTY: DrugInput = {
  brandName: '', dci: '', form: 'Comprimé', dosage: '', laboratory: '', requiresPrescription: false, price: 0,
};

/** Point de départ du scénario : disponibilité d'un médicament, alerte, réservation, mise à jour du stock. */
@Component({
  selector: 'app-drug-list',
  imports: [FormsModule, RouterLink],
  templateUrl: './drug-list.html',
})
export class DrugList {
  private readonly drugApi = inject(DrugApi);
  private readonly pharmacyApi = inject(PharmacyApi);
  private readonly reservationApi = inject(ReservationApi);
  private readonly notificationApi = inject(NotificationApi);
  protected readonly auth = inject(Auth);

  protected readonly drugs = signal<Drug[]>([]);
  protected readonly selected = signal<Drug | null>(null);
  protected readonly stocks = signal<Stock[]>([]);
  protected readonly pharmacies = signal<Map<number, Pharmacy>>(new Map());
  protected readonly error = signal('');
  protected readonly done = signal('');
  protected readonly isPatient = computed(() => this.auth.user()?.roles.includes('PATIENT') ?? false);
  /** Pharmacie du pharmacien connecté : la seule dont il modifie le stock. */
  protected readonly ownPharmacy = computed(() => this.auth.user()?.pharmacyId);

  protected quantity = 1;
  protected city = '';
  protected newStock = 0;
  protected draft: DrugInput = { ...EMPTY };

  constructor() {
    this.pharmacyApi.list('').subscribe({
      next: (all) => this.pharmacies.set(new Map(all.map((p) => [p.id, p]))),
      error: (e) => this.fail(e),
    });
    this.loadDrugs();
  }

  protected select(drug: Drug): void {
    this.done.set('');
    this.error.set('');
    this.selected.set(drug);
    this.loadStocks(drug);
  }

  protected reserve(stock: Stock): void {
    this.run(
      this.reservationApi.create(stock.pharmacyId, stock.drugId, this.quantity),
      'Réservation envoyée à la pharmacie. Suivez-la dans « Réservations ».',
    );
  }

  protected subscribe(drug: Drug): void {
    this.run(
      this.notificationApi.createAlert(drug.id, this.city),
      'Alerte enregistrée : vous serez prévenu dans « Notifications » au retour en stock.',
    );
  }

  protected updateStock(drug: Drug, pharmacyId: number): void {
    this.run(this.drugApi.setStock(pharmacyId, drug.id, this.newStock), 'Stock mis à jour.');
  }

  protected add(): void {
    this.run(this.drugApi.create(this.draft), 'Médicament ajouté.', () => {
      this.draft = { ...EMPTY };
      this.loadDrugs();
    });
  }

  private loadDrugs(): void {
    this.drugApi.list().subscribe({ next: (all) => this.drugs.set(all), error: (e) => this.fail(e) });
  }

  private loadStocks(drug: Drug): void {
    this.drugApi.stocks(drug.id).subscribe({
      next: (found) => this.stocks.set(found.filter((s) => s.available > 0)),
      error: (e) => {
        this.stocks.set([]);
        this.fail(e);
      },
    });
  }

  private run(action: Observable<unknown>, success: string, then?: () => void): void {
    this.done.set('');
    this.error.set('');
    action.subscribe({
      next: () => {
        this.done.set(success);
        const drug = this.selected();
        if (drug) {
          this.loadStocks(drug);
        }
        then?.();
      },
      error: (e) => this.fail(e),
    });
  }

  private fail(e: HttpErrorResponse): void {
    this.error.set(errorMessage(e));
  }
}
