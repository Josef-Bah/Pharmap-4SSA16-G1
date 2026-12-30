import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Availability, PharmapApi, StockItem, errorMessage } from '../pharmap-api';
import { ReferenceData } from '../reference-data';

@Component({
  selector: 'app-search-page',
  imports: [FormsModule],
  template: `
    <h2>Rechercher un médicament</h2>
    <p class="lead">Quelles pharmacies peuvent le fournir, et en quelle quantité.</p>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }

    <div class="grid">
      <form class="card" (ngSubmit)="search()">
        <h3>Pharmacies qui l'ont en stock</h3>
        <div class="row">
          <label>Médicament
            <select name="drug" [ngModel]="drugId()" (ngModelChange)="drugId.set($event)">
              @for (d of ref.drugs(); track d.id) { <option [ngValue]="d.id">{{ d.brandName }} {{ d.dosage }}</option> }
            </select>
          </label>
          <label>Quantité minimale
            <input type="number" min="1" name="min" [ngModel]="minQuantity()" (ngModelChange)="minQuantity.set($event)">
          </label>
          <button type="submit" [disabled]="drugId() === null">Rechercher</button>
        </div>
        @if (results(); as list) {
          @if (list.length === 0) { <p class="empty">Aucune pharmacie ne peut fournir cette quantité.</p> } @else {
            <div class="scroll"><table>
              <thead><tr><th>Pharmacie</th><th class="num">Disponible</th></tr></thead>
              <tbody>
                @for (r of list; track r.id) {
                  <tr><td>{{ ref.pharmacyName(r.pharmacyId) }}</td><td class="num">{{ r.available }}</td></tr>
                }
              </tbody>
            </table></div>
          }
        }
      </form>

      <form class="card" (ngSubmit)="check()">
        <h3>Vérifier une demande d'achat</h3>
        <div class="row">
          <label>Pharmacie
            <select name="pharmacy" [ngModel]="pharmacyId()" (ngModelChange)="pharmacyId.set($event)">
              @for (p of ref.pharmacies(); track p.id) { <option [ngValue]="p.id">{{ p.name }}</option> }
            </select>
          </label>
          <label>Quantité demandée
            <input type="number" min="1" name="qty" [ngModel]="quantity()" (ngModelChange)="quantity.set($event)">
          </label>
          <button type="submit" [disabled]="drugId() === null || pharmacyId() === null">Vérifier</button>
        </div>
        <p class="empty">Le médicament est celui choisi dans la recherche.</p>
        @if (availability(); as a) {
          <p class="notice" [class.ok]="a.sufficient" [class.error]="!a.sufficient" role="status">
            {{ a.sufficient ? 'Quantité disponible' : 'Quantité insuffisante' }} :
            {{ a.requestedQuantity }} demandée(s), {{ a.availableQuantity }} disponible(s).
          </p>
        }
      </form>
    </div>
  `,
})
export class SearchPage implements OnInit {
  private readonly api = inject(PharmapApi);
  protected readonly ref = inject(ReferenceData);

  protected readonly error = signal('');
  protected readonly drugId = signal<number | null>(null);
  protected readonly pharmacyId = signal<number | null>(null);
  protected readonly minQuantity = signal(1);
  protected readonly quantity = signal(2);
  protected readonly results = signal<StockItem[] | null>(null);
  protected readonly availability = signal<Availability | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      await this.ref.load();
      this.drugId.set(this.ref.drugs()[0]?.id ?? null);
      this.pharmacyId.set(this.ref.pharmacies()[0]?.id ?? null);
    } catch (e) {
      this.error.set(errorMessage(e));
    }
  }

  protected async search(): Promise<void> {
    this.error.set('');
    try {
      this.results.set(await firstValueFrom(this.api.whoHas(this.drugId()!, this.minQuantity())));
    } catch (e) {
      this.results.set(null);
      this.error.set(errorMessage(e));
    }
  }

  protected async check(): Promise<void> {
    this.error.set('');
    try {
      this.availability.set(
        await firstValueFrom(this.api.checkAvailability(this.pharmacyId()!, this.drugId()!, this.quantity())),
      );
    } catch (e) {
      this.availability.set(null);
      this.error.set(errorMessage(e));
    }
  }
}
