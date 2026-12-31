import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable, firstValueFrom } from 'rxjs';
import { Hold, PharmapApi, errorMessage } from '../pharmap-api';
import { Auth } from '../auth/auth';
import { ReferenceData } from '../reference-data';

const STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Unités bloquées',
  CONFIRMED: 'Retrait confirmé',
  RELEASED: 'Unités libérées',
  EXPIRED: 'Blocage expiré',
};

@Component({
  selector: 'app-holds-page',
  imports: [FormsModule, DatePipe],
  template: `
    <h2>Réservations</h2>
    <p class="lead">Bloquer des unités, puis confirmer le retrait ou les libérer.</p>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }

    @if (!auth.claims()) {
      <div class="card row">
        <p class="empty">Il faut un compte pour réserver.</p>
        <button type="button" (click)="auth.login()">Se connecter</button>
      </div>
    } @else {
    <form class="card" (ngSubmit)="hold()">
      <div class="row">
        <label>N° de réservation
          <input type="number" min="1" name="reservation" [ngModel]="reservationId()" (ngModelChange)="reservationId.set($event)">
        </label>
        <label>Pharmacie
          <select name="pharmacy" [ngModel]="pharmacyId()" (ngModelChange)="pharmacyId.set($event)">
            @for (p of ref.pharmacies(); track p.id) { <option [ngValue]="p.id">{{ p.name }}</option> }
          </select>
        </label>
        <label>Médicament
          <select name="drug" [ngModel]="drugId()" (ngModelChange)="drugId.set($event)">
            @for (d of ref.drugs(); track d.id) { <option [ngValue]="d.id">{{ d.brandName }} {{ d.dosage }}</option> }
          </select>
        </label>
        <label>Quantité
          <input type="number" min="1" name="quantity" [ngModel]="quantity()" (ngModelChange)="quantity.set($event)">
        </label>
        <button type="submit" [disabled]="pharmacyId() === null || drugId() === null">Bloquer</button>
        @if (auth.isAdmin() || auth.ownPharmacyId() === pharmacyId()) {
          <button type="button" class="ghost" (click)="confirm()">Confirmer le retrait</button>
        }
        <button type="button" class="ghost" (click)="release()">Libérer</button>
      </div>
    </form>
    }

    @if (result(); as h) {
      <div class="card">
        <h3>Réservation {{ h.reservationId }} <span class="tag" [class]="h.status">{{ label(h.status) }}</span></h3>
        <p>{{ h.quantity }} x {{ ref.drugName(h.drugId) }}, {{ ref.pharmacyName(h.pharmacyId) }}.
          Reste {{ h.availableAfter }} unité(s) disponible(s).</p>
        @if (h.status === 'ACTIVE') { <p class="empty">Blocage valable jusqu'au {{ h.expiresAt | date: 'dd/MM/yyyy HH:mm' }}.</p> }
        @if (h.replayed) { <p class="empty">Demande déjà traitée : le stock n'a pas été modifié une deuxième fois.</p> }
      </div>
    }
  `,
})
export class HoldsPage implements OnInit {
  private readonly api = inject(PharmapApi);
  protected readonly ref = inject(ReferenceData);

  protected readonly auth = inject(Auth);
  protected readonly error = signal('');
  protected readonly reservationId = signal(Math.floor(Date.now() / 1000) % 1_000_000);
  protected readonly pharmacyId = signal<number | null>(null);
  protected readonly drugId = signal<number | null>(null);
  protected readonly quantity = signal(2);
  protected readonly result = signal<Hold | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      await this.ref.load();
      this.pharmacyId.set(this.ref.pharmacies()[0]?.id ?? null);
      this.drugId.set(this.ref.drugs()[0]?.id ?? null);
    } catch (e) {
      this.error.set(errorMessage(e));
    }
  }

  protected label(status: string): string {
    return STATUS_LABELS[status] ?? status;
  }

  protected hold(): Promise<void> {
    return this.show(this.api.hold(this.reservationId(), this.pharmacyId()!, this.drugId()!, this.quantity()));
  }

  protected confirm(): Promise<void> {
    return this.show(this.api.confirm(this.reservationId()));
  }

  protected release(): Promise<void> {
    return this.show(this.api.release(this.reservationId()));
  }

  private async show(call: Observable<Hold>): Promise<void> {
    this.error.set('');
    try {
      this.result.set(await firstValueFrom(call));
    } catch (e) {
      this.result.set(null);
      this.error.set(errorMessage(e));
    }
  }
}
