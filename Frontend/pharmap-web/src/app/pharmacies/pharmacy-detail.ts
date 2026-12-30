import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, numberAttribute, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { Auth } from '../auth/auth';
import { Duty, errorMessage, OpeningHours, Pharmacy, PharmacyApi } from './pharmacy.api';

const DAYS: Record<string, string> = {
  MONDAY: 'Lundi',
  TUESDAY: 'Mardi',
  WEDNESDAY: 'Mercredi',
  THURSDAY: 'Jeudi',
  FRIDAY: 'Vendredi',
  SATURDAY: 'Samedi',
  SUNDAY: 'Dimanche',
};

@Component({
  selector: 'app-pharmacy-detail',
  imports: [FormsModule, RouterLink],
  templateUrl: './pharmacy-detail.html',
  styles: `
    .columns { display: grid; grid-template-columns: repeat(auto-fit, minmax(340px, 1fr)); gap: 20px; align-items: start; }
    form { margin-top: 16px; }
    @media (max-width: 420px) { .columns { grid-template-columns: 1fr; } }
  `,
})
export class PharmacyDetail implements OnInit {
  readonly id = input.required({ transform: numberAttribute });

  private readonly api = inject(PharmacyApi);
  private readonly router = inject(Router);
  protected readonly auth = inject(Auth);

  protected readonly days = Object.entries(DAYS);
  protected readonly pharmacy = signal<Pharmacy | null>(null);
  protected readonly hours = signal<OpeningHours[]>([]);
  protected readonly duties = signal<Duty[]>([]);
  protected readonly error = signal('');
  protected readonly confirmingDelete = signal(false);
  /** Simple confort d'affichage : c'est le service qui refuse réellement une action interdite. */
  protected readonly canManage = computed(() => this.auth.canManage(this.id()));

  protected readonly day = signal('MONDAY');
  protected readonly open = signal('08:30');
  protected readonly close = signal('19:30');
  protected readonly start = signal('');
  protected readonly end = signal('');

  ngOnInit(): void {
    this.run(this.api.get(this.id()), (p) => {
      this.pharmacy.set(p);
      this.run(this.api.openingHours(this.id()), (h) => this.hours.set(h));
      this.loadDuties();
    });
  }

  protected dayName(day: string): string {
    return DAYS[day];
  }

  protected addSlot(): void {
    this.saveHours([
      ...this.hours(),
      { dayOfWeek: this.day(), openTime: this.open(), closeTime: this.close() },
    ]);
  }

  protected removeSlot(slot: OpeningHours): void {
    this.saveHours(this.hours().filter((h) => h !== slot));
  }

  protected addDuty(): void {
    this.run(this.api.addDuty(this.id(), this.start(), this.end()), () => this.loadDuties());
  }

  protected removeDuty(duty: Duty): void {
    this.run(this.api.removeDuty(this.id(), duty.id), () => this.loadDuties());
  }

  protected remove(): void {
    this.run(this.api.delete(this.id()), () => this.router.navigate(['/pharmacies']));
  }

  private loadDuties(): void {
    this.run(this.api.duties(this.id()), (d) => this.duties.set(d));
  }

  private saveHours(slots: OpeningHours[]): void {
    this.run(this.api.replaceOpeningHours(this.id(), slots), (h) => this.hours.set(h));
  }

  private run<T>(request: Observable<T>, onSuccess: (value: T) => void): void {
    this.error.set('');
    request.subscribe({
      next: onSuccess,
      error: (e: HttpErrorResponse) => this.error.set(errorMessage(e)),
    });
  }
}
