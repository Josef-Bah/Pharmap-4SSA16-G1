import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Component, computed, inject, signal } from '@angular/core';
import { concatMap, map, range } from 'rxjs';
import { errorMessage } from '../pharmacies/pharmacy.api';

interface Target {
  service: string;
  url: string;
  /** En-tête où l'instance donne son nom. */
  header: string;
}

/** Appelle la Gateway plusieurs fois et montre quelle instance a répondu. */
@Component({
  selector: 'app-load-balancing',
  imports: [FormsModule],
  templateUrl: './load-balancing.html',
})
export class LoadBalancing {
  private readonly http = inject(HttpClient);

  protected readonly targets: Target[] = [
    { service: 'stock-service', url: '/api/stocks?drugId=1', header: 'X-Stock-Instance' },
    { service: 'pharmacy-service', url: '/api/pharmacies', header: 'X-Served-By' },
  ];
  protected target = this.targets[0];
  protected readonly calls = 20;
  protected readonly answers = signal<string[]>([]);
  protected readonly running = signal(false);
  protected readonly error = signal('');
  protected readonly totals = computed(() => {
    const counts = new Map<string, number>();
    for (const instance of this.answers()) {
      counts.set(instance, (counts.get(instance) ?? 0) + 1);
    }
    return [...counts].sort(([a], [b]) => a.localeCompare(b));
  });

  protected start(): void {
    const { url, header } = this.target;
    this.answers.set([]);
    this.error.set('');
    this.running.set(true);
    range(1, this.calls)
      .pipe(
        concatMap(() => this.http.get(url, { observe: 'response' })),
        map((response) => response.headers.get(header) ?? 'inconnue'),
      )
      .subscribe({
        next: (instance) => this.answers.update((all) => [...all, instance]),
        error: (e: HttpErrorResponse) => {
          this.error.set(errorMessage(e));
          this.running.set(false);
        },
        complete: () => this.running.set(false),
      });
  }
}
