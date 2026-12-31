import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Auth } from '../auth/auth';
import { DrugApi } from '../drugs/drug.api';
import { errorMessage } from '../pharmacies/pharmacy.api';
import { Reservation, ReservationAction, ReservationApi } from './reservation.api';

const LABELS: Record<Reservation['status'], string> = {
  PENDING: 'En attente', ACCEPTED: 'Acceptée', PICKED_UP: 'Retirée', CANCELLED: 'Annulée', EXPIRED: 'Expirée',
};

/** Réservations du patient, ou de la pharmacie pour un pharmacien. */
@Component({
  selector: 'app-reservation-list',
  imports: [DatePipe],
  templateUrl: './reservation-list.html',
})
export class ReservationList {
  private readonly api = inject(ReservationApi);
  protected readonly auth = inject(Auth);
  protected readonly labels = LABELS;
  protected readonly reservations = signal<Reservation[]>([]);
  protected readonly drugs = signal<Map<number, string>>(new Map());
  protected readonly error = signal('');

  constructor() {
    // Les noms sont un confort : sans le catalogue, le numéro du médicament s'affiche
    inject(DrugApi).list().subscribe({
      next: (all) => this.drugs.set(new Map(all.map((d) => [d.id, d.brandName]))),
      error: () => undefined,
    });
    this.load();
  }

  protected get isPharmacist(): boolean {
    return this.auth.user()?.roles.includes('PHARMACIST') ?? false;
  }

  protected apply(reservation: Reservation, action: ReservationAction): void {
    this.api.apply(reservation.id, action).subscribe({ next: () => this.load(), error: (e) => this.fail(e) });
  }

  private load(): void {
    const user = this.auth.user();
    if (this.isPharmacist ? !user?.pharmacyId : !user?.roles.includes('PATIENT')) {
      this.error.set('Page réservée aux patients et aux pharmaciens.');
      return;
    }
    const request = this.isPharmacist ? this.api.ofPharmacy(user!.pharmacyId!) : this.api.mine();
    request.subscribe({
      next: (all) => {
        this.reservations.set(all);
        this.error.set('');
      },
      error: (e) => this.fail(e),
    });
  }

  private fail(e: HttpErrorResponse): void {
    this.error.set(errorMessage(e));
  }
}
