import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../api.service';
import { Auth } from '../auth/auth';
import { Pharmacy, Prescription, PrescriptionStatus, STATUS_LABELS } from '../models';
import { StatusBadge } from '../status-badge';

@Component({
  selector: 'app-pharmacist',
  imports: [FormsModule, DatePipe, StatusBadge],
  template: `
    <h1>Espace pharmacien</h1>
    @if (!allowed) {
      <div class="alert alert-ko">Cet espace est réservé aux comptes PHARMACIST et ADMIN.</div>
    } @else {
    <div class="toolbar">
      <label>Ma pharmacie
        <select [(ngModel)]="pharmacyId" (change)="refresh()" [disabled]="!auth.isAdmin()">
          @for (p of pharmacies(); track p.id) { <option [ngValue]="p.id">{{ p.name }}</option> }
        </select>
      </label>
      <label>Statut
        <select [(ngModel)]="status" (change)="refresh()">
          <option value="">Tous</option>
          @for (s of statuses; track s) { <option [value]="s">{{ labels[s] }}</option> }
        </select>
      </label>
      <button class="btn btn-outline" (click)="refresh()">Actualiser</button>
    </div>

    @if (message(); as m) {
      <div class="alert" [class.alert-ok]="m.ok" [class.alert-ko]="!m.ok">{{ m.text }}</div>
    }

    <table class="list">
      <tr><th>N°</th><th>Patient</th><th>Médecin</th><th>Médicaments</th><th>Expire le</th><th>Statut</th><th>Décision</th></tr>
      @for (p of prescriptions(); track p.id) {
        <tr>
          <td>{{ p.id }}</td>
          <td>{{ p.patientKeycloakId }}</td>
          <td>{{ p.doctorName }}</td>
          <td>@for (l of p.lines; track l.id) { <div>{{ l.drugName }} × {{ l.quantity }}</div> }</td>
          <td>{{ p.expiryDate | date: 'dd/MM/yyyy' }}</td>
          <td><app-status-badge [status]="p.status" /></td>
          <td>
            @if (p.status === 'PENDING') {
              <div class="actions">
                <button class="btn btn-small" (click)="validate(p)">Valider</button>
                <input [(ngModel)]="reasons[p.id]" placeholder="Motif du rejet" class="reason-input" />
                <button class="btn btn-small btn-danger" (click)="reject(p)">Rejeter</button>
              </div>
            } @else if (p.rejectionReason) {
              <span class="muted">{{ p.rejectionReason }}</span>
            }
          </td>
        </tr>
      } @empty {
        <tr><td colspan="7" class="muted">Aucune ordonnance.</td></tr>
      }
    </table>
    }`,
})
export class PharmacistPage implements OnInit {
  private readonly api = inject(ApiService);

  readonly pharmacies = signal<Pharmacy[]>([]);
  readonly prescriptions = signal<Prescription[]>([]);
  readonly message = signal<{ ok: boolean; text: string } | null>(null);
  readonly statuses: PrescriptionStatus[] = ['PENDING', 'VALIDATED', 'REJECTED', 'USED', 'EXPIRED'];
  readonly labels = STATUS_LABELS;
  protected readonly auth = inject(Auth);
  protected readonly allowed = this.auth.isAdmin() || this.auth.hasRole('PHARMACIST');
  /** Un pharmacien ne voit que sa pharmacie (claim pharmacyId du jeton) ; un administrateur choisit. */
  pharmacyId = this.auth.user()?.pharmacyId ?? 1;
  status: PrescriptionStatus | '' = '';
  reasons: Record<number, string> = {};

  ngOnInit(): void {
    if (!this.allowed) {
      return;
    }
    this.api.pharmacies().subscribe({ next: p => this.pharmacies.set(p), error: e => this.fail(e) });
    this.refresh();
  }

  refresh(): void {
    this.api.received(this.pharmacyId, this.status).subscribe({
      next: list => this.prescriptions.set([...list].sort((a, b) => b.id - a.id)),
      error: e => this.fail(e),
    });
  }

  validate(p: Prescription): void {
    this.api.validate(p.id).subscribe({
      next: () => { this.message.set({ ok: true, text: `Ordonnance n°${p.id} validée (événement prescription.validated publié).` }); this.refresh(); },
      error: e => this.fail(e),
    });
  }

  reject(p: Prescription): void {
    const reason = (this.reasons[p.id] ?? '').trim();
    if (!reason) {
      this.message.set({ ok: false, text: 'Indiquez le motif du rejet.' });
      return;
    }
    this.api.reject(p.id, reason).subscribe({
      next: () => { this.message.set({ ok: true, text: `Ordonnance n°${p.id} rejetée.` }); this.refresh(); },
      error: e => this.fail(e),
    });
  }

  private fail(e: unknown): void {
    this.message.set({ ok: false, text: errorMessage(e) });
  }
}
