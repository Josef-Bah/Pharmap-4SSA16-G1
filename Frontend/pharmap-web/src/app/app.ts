import { Component, DestroyRef, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Auth } from './auth/auth';
import { NotificationApi } from './notifications/notification.api';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly auth = inject(Auth);
  private readonly notifications = inject(NotificationApi);
  protected readonly unread = this.notifications.unread;

  constructor() {
    this.auth.isAuthenticated().then(() => this.refreshUnread());
    const timer = setInterval(() => this.refreshUnread(), 10000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  /** Une panne de notification-service ne doit pas gêner le reste du site : l'erreur est ignorée ici. */
  private refreshUnread(): void {
    if (this.auth.user()) {
      this.notifications.mine().subscribe({ error: () => undefined });
    }
  }
}
