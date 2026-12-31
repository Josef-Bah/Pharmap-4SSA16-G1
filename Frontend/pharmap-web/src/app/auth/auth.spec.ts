import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Auth } from './auth';
import { tokenInterceptor } from './auth.http';

describe('Auth', () => {
  function headerFor(url: string, token: string | undefined) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([tokenInterceptor])),
        provideHttpClientTesting(),
        { provide: Auth, useValue: { token: () => Promise.resolve(token) } },
      ],
    });
    TestBed.inject(HttpClient).get(url).subscribe();
    return new Promise<string | null>((resolve) =>
      setTimeout(() =>
        resolve(TestBed.inject(HttpTestingController).expectOne(url).request.headers.get('Authorization')),
      ),
    );
  }

  it('should send the token to the gateway', async () => {
    expect(await headerFor('/api/pharmacies', 'abc')).toBe('Bearer abc');
  });

  it('should call public endpoints without header when logged out', async () => {
    expect(await headerFor('/api/pharmacies', undefined)).toBeNull();
  });

  it('should never send the token elsewhere', async () => {
    expect(await headerFor('https://example.org/', 'abc')).toBeNull();
  });

  it('should limit a pharmacist to their own pharmacy', () => {
    const auth = TestBed.inject(Auth);
    expect(auth.canManage(1)).toBe(false);
    auth.user.set({ name: 'Leila', roles: ['PHARMACIST'], pharmacyId: 1 });
    expect([auth.canManage(1), auth.canManage(2), auth.isAdmin()]).toEqual([true, false, false]);
    auth.user.set({ name: 'Sami', roles: ['PATIENT'], pharmacyId: 1 });
    expect(auth.canManage(1)).toBe(false);
    auth.user.set({ name: 'Amine', roles: ['ADMIN'] });
    expect(auth.canManage(2)).toBe(true);
  });
});
