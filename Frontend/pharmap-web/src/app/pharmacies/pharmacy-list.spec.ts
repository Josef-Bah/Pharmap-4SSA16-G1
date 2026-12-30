import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PharmacyList } from './pharmacy-list';

describe('PharmacyList', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  it('should show the pharmacies returned by the gateway', async () => {
    const fixture = TestBed.createComponent(PharmacyList);
    http.expectOne('/api/pharmacies').flush([
      { id: 1, name: 'Pharmacie Lafayette', address: 'x', city: 'Tunis', phone: null },
    ]);
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('Pharmacie Lafayette');
  });

  it('should show the error message of the API', async () => {
    const fixture = TestBed.createComponent(PharmacyList);
    http
      .expectOne('/api/pharmacies')
      .flush({ message: 'Donnée invalide' }, { status: 400, statusText: 'Bad Request' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.error').textContent).toContain('Donnée invalide');
  });
});
