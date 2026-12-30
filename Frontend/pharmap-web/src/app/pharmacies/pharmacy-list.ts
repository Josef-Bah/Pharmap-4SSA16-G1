import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Auth } from '../auth/auth';
import { errorMessage, Pharmacy, PharmacyApi } from './pharmacy.api';

type Mode = 'all' | 'nearby' | 'duty';

@Component({
  selector: 'app-pharmacy-list',
  imports: [FormsModule, RouterLink],
  templateUrl: './pharmacy-list.html',
})
export class PharmacyList {
  private readonly api = inject(PharmacyApi);
  protected readonly auth = inject(Auth);

  protected readonly mode = signal<Mode>('all');
  protected readonly city = signal('');
  protected readonly date = signal('');
  // Centre de Tunis par défaut
  protected readonly lat = signal(36.8065);
  protected readonly lng = signal(10.1815);
  protected readonly radius = signal(10);

  protected readonly pharmacies = signal<Pharmacy[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');

  constructor() {
    this.search();
  }

  protected search(): void {
    const mode = this.mode();
    const request =
      mode === 'nearby'
        ? this.api.nearby(this.lat(), this.lng(), this.radius())
        : mode === 'duty'
          ? this.api.onDuty(this.date())
          : this.api.list(this.city());
    this.loading.set(true);
    this.error.set('');
    request.subscribe({
      next: (found) => {
        this.pharmacies.set(found);
        this.loading.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.pharmacies.set([]);
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }
}
