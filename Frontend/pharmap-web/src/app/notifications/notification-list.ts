import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { Auth } from '../auth/auth';
import { errorMessage } from '../pharmacies/pharmacy.api';
import { Alert, EventLog, Notification, NotificationApi } from './notification.api';

/** Boîte de réception, alertes du patient et, pour l'ADMIN, journal des événements RabbitMQ. */
@Component({
  selector: 'app-notification-list',
  imports: [DatePipe],
  templateUrl: './notification-list.html',
})
export class NotificationList {
  private readonly api = inject(NotificationApi);
  protected readonly auth = inject(Auth);
  protected readonly notifications = signal<Notification[]>([]);
  protected readonly alerts = signal<Alert[]>([]);
  protected readonly events = signal<EventLog[]>([]);
  protected readonly error = signal('');
  protected readonly isPatient = computed(() => this.auth.user()?.roles.includes('PATIENT') ?? false);

  constructor() {
    this.load();
    const timer = setInterval(() => this.load(), 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  protected markRead(n: Notification): void {
    this.run(this.api.markRead(n.id));
  }

  protected remove(n: Notification): void {
    this.run(this.api.remove(n.id));
  }

  protected removeAlert(a: Alert): void {
    this.run(this.api.removeAlert(a.id));
  }

  private load(): void {
    this.fill(this.api.mine(), (all) => this.notifications.set(all));
    if (this.isPatient()) {
      this.fill(this.api.alerts(), (all) => this.alerts.set(all));
    }
    if (this.auth.isAdmin()) {
      this.fill(this.api.events(), (all) => this.events.set(all));
    }
  }

  private fill<T>(request: Observable<T>, use: (value: T) => void): void {
    request.subscribe({
      next: (value) => {
        use(value);
        this.error.set('');
      },
      error: (e) => this.fail(e),
    });
  }

  private run(action: Observable<unknown>): void {
    action.subscribe({ next: () => this.load(), error: (e) => this.fail(e) });
  }

  private fail(e: HttpErrorResponse): void {
    this.error.set(errorMessage(e));
  }
}
