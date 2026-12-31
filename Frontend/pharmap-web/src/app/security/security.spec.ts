import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Auth } from '../auth/auth';
import { Security } from './security';

describe('Security', () => {
  afterEach(() => vi.unstubAllGlobals());

  /** Lance les tests en pharmacien de la pharmacie 1, face à une Gateway simulée. */
  async function run(answer: (method: string, url: string, token: boolean) => number) {
    vi.stubGlobal('fetch', (url: string, init: { method: string; headers: Record<string, string> }) =>
      Promise.resolve({ status: answer(init.method, url, 'Authorization' in init.headers) }),
    );
    TestBed.configureTestingModule({
      providers: [
        {
          provide: Auth,
          useValue: {
            user: signal({ name: 'Leila', roles: ['PHARMACIST'], pharmacyId: 1 }),
            isAdmin: () => false,
            canManage: (id: number) => id === 1,
            token: () => Promise.resolve('abc'),
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(Security);
    await fixture.whenStable();
    fixture.nativeElement.querySelector('button').click();
    await vi.waitFor(async () => {
      await fixture.whenStable();
      expect(fixture.nativeElement.querySelector('[role=status]')).not.toBeNull();
    });
    return fixture.nativeElement.querySelector('[role=status]').textContent;
  }

  it('should accept a gateway that enforces the rights', async () => {
    const status = await run((method, url, token) => {
      if (method === 'GET') return 200;
      if (!token) return 401;
      return url === '/api/pharmacies/1/duties/0' ? 404 : 403;
    });
    expect(status).toContain('5 test(s) conforme(s) sur 5');
  });

  it('should report a gateway without security', async () => {
    const status = await run((method) => (method === 'GET' ? 200 : method === 'POST' ? 400 : 404));
    expect(status).toContain('1 test(s) conforme(s) sur 5');
  });
});
