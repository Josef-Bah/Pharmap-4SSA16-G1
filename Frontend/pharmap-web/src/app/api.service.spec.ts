import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApiService, errorMessage } from './api.service';

describe('ApiService', () => {
  let api: ApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(ApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('never sends a patient id: the backend reads it from the token', () => {
    api.deposit({ pharmacyId: 1, doctorName: 'Dr X', issueDate: '2026-12-08', expiryDate: '2027-01-08',
      lines: [{ drugId: 1, quantity: 2, posology: '' }] }).subscribe();
    const req = http.expectOne('/api/prescriptions');
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.has('X-Patient-Id')).toBe(false);
    req.flush({ id: 1 });
  });

  it('filters the pharmacy list by status', () => {
    api.received(1, 'PENDING').subscribe();
    http.expectOne('/api/prescriptions/pharmacy/1?status=PENDING').flush([]);
  });

  it('rejects with the reason in the body', () => {
    api.reject(4, 'Signature absente').subscribe();
    const req = http.expectOne('/api/prescriptions/4/reject');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ reason: 'Signature absente' });
    req.flush({});
  });

  it('turns backend errors into readable messages', () => {
    const conflict = new HttpErrorResponse({ status: 409, error: { message: 'Médicament retiré' } });
    expect(errorMessage(conflict)).toBe('409 : Médicament retiré');
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toContain('Gateway injoignable');
    expect(errorMessage(new HttpErrorResponse({ status: 401 }))).toContain('connectez-vous');
  });
});
