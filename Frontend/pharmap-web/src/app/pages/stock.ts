import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom, forkJoin } from 'rxjs';
import { LEVEL_LABELS, Movement, PharmapApi, StockItem, StockLevel, StockSummary, errorMessage } from '../pharmap-api';
import { Auth } from '../auth/auth';
import { ReferenceData } from '../reference-data';

@Component({
  selector: 'app-stock-page',
  imports: [FormsModule, DatePipe, RouterLink],
  template: `
    <h2>Stock par pharmacie</h2>
    <p class="lead">Quantités, seuils d'alerte et historique des mouvements.</p>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }
    @if (success()) { <p class="notice ok" role="status">{{ success() }}</p> }

    @if (!canUse()) {
      <div class="card row">
        <p class="empty">Cette page est réservée aux pharmaciens et aux administrateurs.</p>
        @if (!auth.claims()) { <button type="button" (click)="auth.login()">Se connecter</button> }
      </div>
    }

    @if (canUse() && loaded() && (ref.pharmacies().length === 0 || ref.drugs().length === 0)) {
      <div class="card">
        <p class="empty">Il faut au moins une pharmacie et un médicament.
          <a routerLink="/referentiels">Les ajouter</a></p>
      </div>
    }

    @if (canUse() && pharmacies().length > 0) {
      <div class="card row">
        <label>Pharmacie
          <select name="pharmacy" [ngModel]="pharmacyId()" (ngModelChange)="pharmacyId.set($event); refresh()">
            @for (p of pharmacies(); track p.id) { <option [ngValue]="p.id">{{ p.name }}, {{ p.city }}</option> }
          </select>
        </label>
        <label>Niveau
          <select name="level" [ngModel]="level()" (ngModelChange)="level.set($event); refresh()">
            <option value="">Tous</option>
            <option value="AVAILABLE">Disponible</option>
            <option value="LOW">Stock bas</option>
            <option value="OUT_OF_STOCK">Rupture</option>
          </select>
        </label>
        <button type="button" class="ghost" (click)="refresh()">Actualiser</button>
      </div>

      @if (summary(); as s) {
        <div class="tiles">
          <div class="tile"><strong>{{ s.references }}</strong><span>Références</span></div>
          <div class="tile"><strong>{{ s.availableUnits }}</strong><span>Unités disponibles</span></div>
          <div class="tile"><strong>{{ s.reservedUnits }}</strong><span>Unités réservées</span></div>
          <div class="tile"><strong>{{ s.lowStock }}</strong><span>Stocks bas</span></div>
          <div class="tile"><strong>{{ s.outOfStock }}</strong><span>Ruptures</span></div>
        </div>
      }

      <div class="card">
        <h3>Articles</h3>
        @if (items().length === 0) {
          <p class="empty">Aucun article pour cette sélection.</p>
        } @else {
          <div class="scroll"><table>
            <thead><tr>
              <th>Médicament</th><th class="num">Quantité</th><th class="num">Réservé</th>
              <th class="num">Disponible</th><th class="num">Seuil</th><th>Niveau</th><th>Actions</th>
            </tr></thead>
            <tbody>
              @for (item of items(); track item.id) {
                <tr>
                  <td>{{ ref.drugName(item.drugId) }}</td>
                  <td class="num">{{ item.quantity }}</td>
                  <td class="num">{{ item.reservedQuantity }}</td>
                  <td class="num">{{ item.available }}</td>
                  <td class="num">{{ item.lowStockThreshold }}</td>
                  <td><span class="tag" [class]="item.level">{{ labels[item.level] }}</span></td>
                  <td>
                    <button type="button" class="ghost small" (click)="edit(item)">Modifier</button>
                    <button type="button" class="ghost small" (click)="showHistory(item)">Historique</button>
                    @if (auth.isAdmin()) { <button type="button" class="ghost small" (click)="remove(item)">Supprimer</button> }
                  </td>
                </tr>
              }
            </tbody>
          </table></div>
        }
      </div>

      <form class="card" (ngSubmit)="save()">
        <h3>Ajouter ou modifier un article</h3>
        <div class="row">
          <label>Médicament
            <select name="drug" [ngModel]="drugId()" (ngModelChange)="drugId.set($event)">
              @for (d of ref.drugs(); track d.id) { <option [ngValue]="d.id">{{ d.brandName }} {{ d.dosage }}</option> }
            </select>
          </label>
          <label>Quantité
            <input type="number" min="0" name="quantity" [ngModel]="quantity()" (ngModelChange)="quantity.set($event)">
          </label>
          <label>Seuil d'alerte
            <input type="number" min="0" name="threshold" [ngModel]="threshold()" (ngModelChange)="threshold.set($event)">
          </label>
          <button type="submit" [disabled]="busy() || drugId() === null">Enregistrer</button>
        </div>
      </form>

      @if (historyOf(); as item) {
        <div class="card">
          <h3>Historique : {{ ref.drugName(item.drugId) }}</h3>
          @if (movements().length === 0) { <p class="empty">Aucun mouvement.</p> } @else {
            <div class="scroll"><table>
              <thead><tr><th>Date</th><th>Type</th><th class="num">Quantité</th><th>Réservation</th><th>Note</th></tr></thead>
              <tbody>
                @for (m of movements(); track m.id) {
                  <tr>
                    <td>{{ m.createdAt | date: 'dd/MM/yyyy HH:mm:ss' }}</td><td>{{ m.type }}</td>
                    <td class="num">{{ m.quantity }}</td><td>{{ m.reservationId ?? '' }}</td><td>{{ m.note }}</td>
                  </tr>
                }
              </tbody>
            </table></div>
          }
        </div>
      }
    }
  `,
})
export class StockPage implements OnInit {
  private readonly api = inject(PharmapApi);
  protected readonly ref = inject(ReferenceData);
  protected readonly auth = inject(Auth);
  protected readonly labels = LEVEL_LABELS;

  /** Confort d'affichage : le contrôle réel est fait par stock-service. */
  protected readonly canUse = computed(() => this.auth.isAdmin() || this.auth.ownPharmacyId() !== null);
  protected readonly pharmacies = computed(() =>
    this.ref.pharmacies().filter((p) => this.auth.isAdmin() || p.id === this.auth.ownPharmacyId()),
  );

  protected readonly loaded = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly success = signal('');
  protected readonly pharmacyId = signal<number | null>(null);
  protected readonly level = signal<StockLevel | ''>('');
  protected readonly items = signal<StockItem[]>([]);
  protected readonly summary = signal<StockSummary | null>(null);
  protected readonly drugId = signal<number | null>(null);
  protected readonly quantity = signal(20);
  protected readonly threshold = signal(5);
  protected readonly historyOf = signal<StockItem | null>(null);
  protected readonly movements = signal<Movement[]>([]);

  async ngOnInit(): Promise<void> {
    if (!this.canUse()) return;
    try {
      await this.ref.load();
      this.pharmacyId.set(this.pharmacies()[0]?.id ?? null);
      this.drugId.set(this.ref.drugs()[0]?.id ?? null);
      this.loaded.set(true);
    } catch (e) {
      this.error.set(errorMessage(e));
      return;
    }
    await this.refresh();
  }

  protected async refresh(): Promise<void> {
    const id = this.pharmacyId();
    if (id === null) return;
    this.historyOf.set(null);
    try {
      const { items, summary } = await firstValueFrom(
        forkJoin({ items: this.api.stockOfPharmacy(id, this.level()), summary: this.api.summary(id) }),
      );
      this.items.set(items);
      this.summary.set(summary);
      this.error.set('');
    } catch (e) {
      this.error.set(errorMessage(e));
    }
  }

  protected edit(item: StockItem): void {
    this.drugId.set(item.drugId);
    this.quantity.set(item.quantity);
    this.threshold.set(item.lowStockThreshold);
  }

  protected async save(): Promise<void> {
    const pharmacyId = this.pharmacyId();
    const drugId = this.drugId();
    if (pharmacyId === null || drugId === null) return;
    await this.run(
      () => firstValueFrom(this.api.setStock(pharmacyId, drugId, this.quantity(), this.threshold())),
      `Stock enregistré : ${this.ref.drugName(drugId)}.`,
    );
  }

  protected async remove(item: StockItem): Promise<void> {
    await this.run(() => firstValueFrom(this.api.deleteStock(item.id)), 'Article supprimé.');
  }

  protected async showHistory(item: StockItem): Promise<void> {
    try {
      this.movements.set(await firstValueFrom(this.api.movements(item.id)));
      this.historyOf.set(item);
    } catch (e) {
      this.error.set(errorMessage(e));
    }
  }

  private async run(action: () => Promise<unknown>, done: string): Promise<void> {
    this.busy.set(true);
    this.success.set('');
    try {
      await action();
      await this.refresh();
      this.success.set(done);
    } catch (e) {
      this.error.set(errorMessage(e));
    } finally {
      this.busy.set(false);
    }
  }
}
