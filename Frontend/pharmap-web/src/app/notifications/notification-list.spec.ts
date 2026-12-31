import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Auth } from '../auth/auth';
import { NotificationApi } from './notification.api';
import { NotificationList } from './notification-list';

const NOTIFICATION = { id: 'a:1', title: 'Retour en stock', message: 'Panadol est disponible', read: false, createdAt: '2026-12-31T08:00:00Z' };

describe('NotificationList', () => {
  it('shows the inbox, counts the unread ones and marks one as read', () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        { provide: Auth, useValue: { user: signal({ roles: ['PATIENT'] }), isAdmin: () => false } },
      ],
    });
    const fixture = TestBed.createComponent(NotificationList);
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/notifications/me').flush([NOTIFICATION]);
    http.expectOne('/api/alerts/me').flush([{ id: 'x', drugId: 2, drugName: null, city: null }]);
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Panadol est disponible');
    expect(page.textContent).toContain('n° 2');
    expect(TestBed.inject(NotificationApi).unread()).toBe(1);

    page.querySelector('button')!.click();
    expect(http.expectOne('/api/notifications/a%3A1/read').request.method).toBe('PATCH');
    fixture.destroy();
  });
});
