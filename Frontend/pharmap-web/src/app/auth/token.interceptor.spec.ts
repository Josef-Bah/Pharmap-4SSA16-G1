import { HttpClient, HttpContext, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Auth } from './auth';
import { WITHOUT_TOKEN, tokenInterceptor } from './token.interceptor';

const tick = () => new Promise((resolve) => setTimeout(resolve));

describe('tokenInterceptor', () => {
  let token: string | undefined;
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    token = 'abc';
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([tokenInterceptor])),
        provideHttpClientTesting(),
        { provide: Auth, useValue: { token: async () => token } },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  async function authorizationOf(url: string, context = new HttpContext()): Promise<string | null> {
    http.get(url, { context }).subscribe();
    await tick();
    return backend.expectOne(url).request.headers.get('Authorization');
  }

  it('adds the token to gateway calls', async () => {
    expect(await authorizationOf('/api/stocks/pharmacy/1')).toBe('Bearer abc');
  });

  it('never sends the token to another site', async () => {
    expect(await authorizationOf('https://example.com/api/')).toBeNull();
  });

  it('sends nothing when nobody is connected or on request', async () => {
    expect(await authorizationOf('/api/stocks', new HttpContext().set(WITHOUT_TOKEN, true))).toBeNull();
    token = undefined;
    expect(await authorizationOf('/api/drugs')).toBeNull();
  });
});
