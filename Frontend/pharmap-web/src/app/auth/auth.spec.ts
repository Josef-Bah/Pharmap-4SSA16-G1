import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Auth } from './auth';
import { tokenInterceptor } from './auth.http';

describe('Auth', () => {
  async function headerFor(url: string, token: string | undefined): Promise<string | null> {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([tokenInterceptor])),
        provideHttpClientTesting(),
        { provide: Auth, useValue: { token: () => Promise.resolve(token) } },
      ],
    });
    TestBed.inject(HttpClient).get(url).subscribe();
    await new Promise((resolve) => setTimeout(resolve));
    return TestBed.inject(HttpTestingController).expectOne(url).request.headers.get('Authorization');
  }

  it('sends the token to the gateway only', async () => {
    expect(await headerFor('/api/prescriptions/me', 'abc')).toBe('Bearer abc');
  });

  it('never sends the token to another site', async () => {
    expect(await headerFor('https://example.org/', 'abc')).toBeNull();
  });

  it('knows the roles of the user', () => {
    const auth = TestBed.inject(Auth);
    expect(auth.hasRole('PATIENT')).toBe(false);
    auth.user.set({ name: 'Sami', roles: ['PATIENT'] });
    expect([auth.hasRole('PATIENT'), auth.hasRole('PHARMACIST'), auth.isAdmin()]).toEqual([true, false, false]);
  });
});
