import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { DrugInput, PharmacyInput, PharmapApi, errorMessage } from '../pharmap-api';
import { Auth } from '../auth/auth';
import { ReferenceData } from '../reference-data';

const DEMO_PHARMACIES: PharmacyInput[] = [
  { name: 'Pharmacie El Ghazela', address: 'Avenue de la Technologie', city: 'Ariana' },
  { name: 'Pharmacie du Lac', address: 'Rue du Lac Biwa', city: 'Tunis' },
];
const DEMO_DRUGS: DrugInput[] = [
  { brandName: 'Doliprane', dci: 'Paracétamol', form: 'Comprimé', dosage: '1000 mg', requiresPrescription: false, price: 4.2 },
  { brandName: 'Amoxil', dci: 'Amoxicilline', form: 'Gélule', dosage: '500 mg', requiresPrescription: true, price: 9.8 },
  { brandName: 'Ventoline', dci: 'Salbutamol', form: 'Inhalateur', dosage: '100 µg', requiresPrescription: true, price: 7.5 },
];

@Component({
  selector: 'app-references-page',
  imports: [FormsModule],
  template: `
    <h2>Pharmacies et médicaments</h2>
    <p class="lead">stock-service vérifie auprès de ces deux services que les références existent.</p>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
    @if (success()) { <p class="notice ok" role="status">{{ success() }}</p> }

    @if (loaded() && ref.pharmacies().length === 0 && ref.drugs().length === 0) {
      <div class="card row">
        <p class="empty">Les bases sont vides.</p>
        @if (auth.isAdmin()) {
          <button type="button" [disabled]="busy()" (click)="loadDemo()">Charger des données de démonstration</button>
        } @else {
          <p class="empty">Connectez-vous avec le compte admin pour charger des données de démonstration.</p>
        }
      </div>
    }

    <div class="grid">
      <section class="card">
        <h3>Pharmacies</h3>
        @if (ref.pharmacies().length > 0) {
          <div class="scroll"><table>
            <thead><tr><th class="num">N°</th><th>Nom</th><th>Ville</th></tr></thead>
            <tbody>@for (p of ref.pharmacies(); track p.id) {
              <tr><td class="num">{{ p.id }}</td><td>{{ p.name }}</td><td>{{ p.city }}</td></tr>
            }</tbody>
          </table></div>
        } @else { <p class="empty">Aucune pharmacie.</p> }
        @if (auth.isAdmin()) {
        <form class="row add" (ngSubmit)="addPharmacy()">
          <label>Nom <input name="name" required [(ngModel)]="pharmacy.name"></label>
          <label>Adresse <input name="address" required [(ngModel)]="pharmacy.address"></label>
          <label>Ville <input name="city" required [(ngModel)]="pharmacy.city"></label>
          <button type="submit" [disabled]="busy()">Ajouter</button>
        </form>
        }
      </section>

      <section class="card">
        <h3>Médicaments</h3>
        @if (ref.drugs().length > 0) {
          <div class="scroll"><table>
            <thead><tr><th class="num">N°</th><th>Nom</th><th>DCI</th><th class="num">Prix (DT)</th></tr></thead>
            <tbody>@for (d of ref.drugs(); track d.id) {
              <tr><td class="num">{{ d.id }}</td><td>{{ d.brandName }} {{ d.dosage }}</td><td>{{ d.dci }}</td><td class="num">{{ d.price.toFixed(3) }}</td></tr>
            }</tbody>
          </table></div>
        } @else { <p class="empty">Aucun médicament.</p> }
        @if (auth.isAdmin()) {
        <form class="row add" (ngSubmit)="addDrug()">
          <label>Nom <input name="brand" required [(ngModel)]="drug.brandName"></label>
          <label>DCI <input name="dci" required [(ngModel)]="drug.dci"></label>
          <label>Forme <input name="form" required [(ngModel)]="drug.form"></label>
          <label>Dosage <input name="dosage" required [(ngModel)]="drug.dosage"></label>
          <label>Prix (DT) <input type="number" min="0" step="0.001" name="price" [(ngModel)]="drug.price"></label>
          <label class="check"><input type="checkbox" name="rx" [(ngModel)]="drug.requiresPrescription"> Sur ordonnance</label>
          <button type="submit" [disabled]="busy()">Ajouter</button>
        </form>
        }
      </section>
    </div>
  `,
  styles: `.add { margin-top: 16px; } .add input:not([type=number], [type=checkbox]) { width: 150px; }`,
})
export class ReferencesPage implements OnInit {
  private readonly api = inject(PharmapApi);
  protected readonly ref = inject(ReferenceData);

  protected readonly auth = inject(Auth);
  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly success = signal('');
  protected pharmacy = this.emptyPharmacy();
  protected drug = this.emptyDrug();

  async ngOnInit(): Promise<void> {
    await this.run(async () => this.loaded.set(true), '');
  }

  protected addPharmacy(): Promise<void> {
    return this.run(async () => {
      await firstValueFrom(this.api.createPharmacy(this.pharmacy));
      this.pharmacy = this.emptyPharmacy();
    }, 'Pharmacie ajoutée.');
  }

  protected addDrug(): Promise<void> {
    return this.run(async () => {
      await firstValueFrom(this.api.createDrug(this.drug));
      this.drug = this.emptyDrug();
    }, 'Médicament ajouté.');
  }

  protected loadDemo(): Promise<void> {
    return this.run(async () => {
      const pharmacies = [];
      for (const p of DEMO_PHARMACIES) pharmacies.push(await firstValueFrom(this.api.createPharmacy(p)));
      const drugs = [];
      for (const d of DEMO_DRUGS) drugs.push(await firstValueFrom(this.api.createDrug(d)));
      // Un article disponible, un stock bas et une rupture par pharmacie
      const quantities = [40, 3, 0];
      for (const p of pharmacies) {
        for (const [i, d] of drugs.entries()) {
          await firstValueFrom(this.api.setStock(p.id, d.id, quantities[i], 5));
        }
      }
    }, 'Données de démonstration chargées : 2 pharmacies, 3 médicaments et leur stock.');
  }

  private async run(action: () => Promise<unknown>, done: string): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    this.success.set('');
    try {
      await action();
      await this.ref.load();
      this.success.set(done);
    } catch (e) {
      this.error.set(errorMessage(e));
    } finally {
      this.busy.set(false);
    }
  }

  private emptyPharmacy(): PharmacyInput {
    return { name: '', address: '', city: '' };
  }

  private emptyDrug(): DrugInput {
    return { brandName: '', dci: '', form: '', dosage: '', requiresPrescription: false, price: 0 };
  }
}
