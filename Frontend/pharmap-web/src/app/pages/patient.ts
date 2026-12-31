import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../api.service';
import { Auth } from '../auth/auth';
import { Availability, Drug, GenericsReport, LineRequest, Pharmacy, Prescription, Quote } from '../models';
import { StatusBadge } from '../status-badge';

type Panel = { id: number; kind: 'quote' | 'generics' | 'availability' };

@Component({
  selector: 'app-patient',
  imports: [FormsModule, DatePipe, DecimalPipe, StatusBadge],
  templateUrl: './patient.html',
})
export class PatientPage implements OnInit {
  private readonly api = inject(ApiService);

  protected readonly auth = inject(Auth);

  readonly pharmacies = signal<Pharmacy[]>([]);
  readonly drugs = signal<Drug[]>([]);
  readonly prescriptions = signal<Prescription[]>([]);
  readonly message = signal<{ ok: boolean; text: string } | null>(null);
  readonly loading = signal(false);

  // formulaire de dépôt
  pharmacyId: number | null = 1;
  doctorName = 'Dr. Amira Ben Salah';
  issueDate = new Date().toISOString().slice(0, 10);
  expiryDate = new Date(Date.now() + 30 * 86400000).toISOString().slice(0, 10);
  lines: LineRequest[] = [{ drugId: 1, quantity: 2, posology: '1 comprimé matin et soir' }];

  // détails (devis, génériques, disponibilité)
  readonly panel = signal<Panel | null>(null);
  readonly quote = signal<Quote | null>(null);
  readonly generics = signal<GenericsReport | null>(null);
  readonly availability = signal<Availability | null>(null);

  ngOnInit(): void {
    if (!this.auth.hasRole('PATIENT')) {
      return;
    }
    this.api.pharmacies().subscribe({ next: p => this.pharmacies.set(p), error: e => this.fail(e) });
    this.api.drugs().subscribe({ next: d => this.drugs.set(d), error: e => this.fail(e) });
    this.refresh();
  }

  refresh(): void {
    this.api.myPrescriptions().subscribe({
      next: list => this.prescriptions.set([...list].sort((a, b) => b.id - a.id)),
      error: e => this.fail(e),
    });
  }

  addLine(): void {
    this.lines = [...this.lines, { drugId: null, quantity: 1, posology: '' }];
  }

  removeLine(i: number): void {
    this.lines = this.lines.filter((_, idx) => idx !== i);
  }

  submit(): void {
    if (!this.pharmacyId) {
      this.message.set({ ok: false, text: 'Choisissez une pharmacie.' });
      return;
    }
    this.loading.set(true);
    this.api.deposit({
      pharmacyId: this.pharmacyId, doctorName: this.doctorName,
      issueDate: this.issueDate, expiryDate: this.expiryDate, lines: this.lines,
    }).subscribe({
      next: p => {
        this.loading.set(false);
        this.message.set({ ok: true, text: `Ordonnance n°${p.id} déposée : en attente de validation par la pharmacie.` });
        this.refresh();
      },
      error: e => { this.loading.set(false); this.fail(e); },
    });
  }

  withdraw(p: Prescription): void {
    this.api.withdraw(p.id).subscribe({
      next: () => { this.message.set({ ok: true, text: `Ordonnance n°${p.id} retirée.` }); this.refresh(); },
      error: e => this.fail(e),
    });
  }

  show(id: number, kind: Panel['kind']): void {
    this.panel.set({ id, kind });
    this.quote.set(null); this.generics.set(null); this.availability.set(null);
    const done = { error: (e: unknown) => this.fail(e) };
    if (kind === 'quote') this.api.quote(id).subscribe({ next: q => this.quote.set(q), ...done });
    if (kind === 'generics') this.api.generics(id).subscribe({ next: g => this.generics.set(g), ...done });
    if (kind === 'availability') this.api.availability(id).subscribe({ next: a => this.availability.set(a), ...done });
  }

  pharmacyName(id: number): string {
    return this.pharmacies().find(p => p.id === id)?.name ?? `Pharmacie ${id}`;
  }

  drugLabel(d: Drug): string {
    const withdrawn = d.status === 'WITHDRAWN' ? ' (retiré du marché)' : '';
    return `${d.brandName}${d.price != null ? ' · ' + d.price + ' DT' : ''}${withdrawn}`;
  }

  private fail(e: unknown): void {
    this.message.set({ ok: false, text: errorMessage(e) });
  }
}
