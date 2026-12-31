import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';

export interface Notification {
  id: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface Alert {
  id: string;
  drugId: number;
  drugName: string | null;
  city: string | null;
}

/** Événement reçu de RabbitMQ par notification-service. */
export interface EventLog {
  id: string;
  eventType: string;
  author: string;
  notifications: number;
  receivedAt: string;
}

/** notification-service, à travers la Gateway. */
@Injectable({ providedIn: 'root' })
export class NotificationApi {
  private readonly http = inject(HttpClient);
  /** Nombre affiché dans le menu. */
  readonly unread = signal(0);

  mine(): Observable<Notification[]> {
    return this.http
      .get<Notification[]>('/api/notifications/me')
      .pipe(tap((all) => this.unread.set(all.filter((n) => !n.read).length)));
  }

  markRead(id: string): Observable<Notification> {
    return this.http.patch<Notification>(`/api/notifications/${encodeURIComponent(id)}/read`, null);
  }

  remove(id: string): Observable<void> {
    return this.http.delete<void>(`/api/notifications/${encodeURIComponent(id)}`);
  }

  alerts(): Observable<Alert[]> {
    return this.http.get<Alert[]>('/api/alerts/me');
  }

  createAlert(drugId: number, city: string): Observable<Alert> {
    return this.http.post<Alert>('/api/alerts', { drugId, city: city.trim() || null });
  }

  removeAlert(id: string): Observable<void> {
    return this.http.delete<void>(`/api/alerts/${id}`);
  }

  events(): Observable<EventLog[]> {
    return this.http.get<EventLog[]>('/api/notifications/events');
  }
}
