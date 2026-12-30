import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { PharmapApi, errorMessage } from '../pharmap-api';
import { ReferenceData } from '../reference-data';

@Component({
  selector: 'app-load-balancing-page',
  imports: [FormsModule],
  template: `
    <h2>Load balancing</h2>
    <p class="lead">Chaque requête passe par l'API Gateway, qui choisit une instance de stock-service au hasard (stratégie Random).</p>

    @if (error()) { <p class="notice error" role="alert">{{ error() }}</p> }

    <form class="card row" (ngSubmit)="run()">
      <label>Nombre de requêtes
        <input type="number" min="1" max="200" name="count" [ngModel]="count()" (ngModelChange)="count.set($event)">
      </label>
      <button type="submit" [disabled]="running()">{{ running() ? 'Envoi en cours' : 'Envoyer les requêtes' }}</button>
    </form>

    @if (calls().length > 0) {
      <div class="card">
        <h3>Répartition sur {{ calls().length }} requête(s)</h3>
        @for (r of stats(); track r.instance) {
          <div class="bar">
            <span>{{ r.instance }}</span>
            <span class="track"><span class="fill" [style.width.%]="r.percent"></span></span>
            <strong>{{ r.count }} ({{ r.percent }} %)</strong>
          </div>
        }
        <h3 class="order">Ordre des réponses</h3>
        <ol>@for (c of calls(); track $index) { <li>{{ c }}</li> }</ol>
      </div>
    }
  `,
  styles: `
    .bar { display: grid; grid-template-columns: 170px 1fr 110px; align-items: center; gap: 12px; margin-bottom: 8px; }
    .track { height: 16px; background: var(--soft); border-radius: 4px; overflow: hidden; }
    .fill { display: block; height: 100%; background: var(--brand); }
    .order { margin-top: 20px; }
    ol { columns: 200px; margin: 0; padding-left: 28px; font-variant-numeric: tabular-nums; }
    @media (max-width: 600px) { .bar { grid-template-columns: 1fr auto; } .track { grid-column: 1 / -1; grid-row: 2; } }
  `,
})
export class LoadBalancingPage implements OnInit {
  private readonly api = inject(PharmapApi);
  private readonly ref = inject(ReferenceData);

  protected readonly count = signal(20);
  protected readonly running = signal(false);
  protected readonly error = signal('');
  protected readonly calls = signal<string[]>([]);
  protected readonly stats = computed(() => {
    const totals = new Map<string, number>();
    for (const instance of this.calls()) totals.set(instance, (totals.get(instance) ?? 0) + 1);
    return [...totals.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([instance, count]) => ({
      instance,
      count,
      percent: Math.round((count / this.calls().length) * 100),
    }));
  });

  async ngOnInit(): Promise<void> {
    try {
      await this.ref.load();
    } catch (e) {
      this.error.set(errorMessage(e));
    }
  }

  protected async run(): Promise<void> {
    const pharmacy = this.ref.pharmacies()[0];
    if (!pharmacy) {
      this.error.set("Ajoutez d'abord une pharmacie dans « Pharmacies et médicaments ».");
      return;
    }
    this.running.set(true);
    this.error.set('');
    this.calls.set([]);
    try {
      for (let i = 0; i < Math.min(this.count(), 200); i++) {
        const response = await firstValueFrom(this.api.probeStock(pharmacy.id));
        this.calls.update((list) => [...list, response.headers.get('X-Stock-Instance') ?? 'instance inconnue']);
      }
    } catch (e) {
      this.error.set(errorMessage(e));
    } finally {
      this.running.set(false);
    }
  }
}
