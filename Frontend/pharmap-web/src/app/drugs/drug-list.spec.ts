import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Auth } from '../auth/auth';
import { DrugList } from './drug-list';

const PANADOL = { id: 2, brandName: 'Panadol', dci: 'Paracétamol', form: 'Comprimé', dosage: '500 mg', requiresPrescription: false, price: 4.5 };

function open(user: object | null) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
      { provide: Auth, useValue: { user: signal(user), isAdmin: () => false, login: () => undefined } },
    ],
  });
  const fixture = TestBed.createComponent(DrugList);
  const http = TestBed.inject(HttpTestingController);
  http.expectOne('/api/pharmacies').flush([{ id: 1, name: 'Pharmacie Lafayette', city: 'Tunis' }]);
  http.expectOne('/api/drugs').flush([PANADOL]);
  fixture.detectChanges();
  const page = fixture.nativeElement as HTMLElement;
  const click = (label: string) => {
    [...page.querySelectorAll('button')].find((b) => b.textContent?.trim() === label)!.click();
    fixture.detectChanges();
  };
  const stocks = (available: number) => {
    http.expectOne('/api/stocks?drugId=2').flush([{ pharmacyId: 1, drugId: 2, available }]);
    fixture.detectChanges();
  };
  return { page, http, click, stocks };
}

describe('DrugList', () => {
  it('lets a patient reserve in a pharmacy that has stock', () => {
    const { page, http, click, stocks } = open({ roles: ['PATIENT'] });
    click('Disponibilité');
    stocks(8);
    expect(page.textContent).toContain('Pharmacie Lafayette');
    click('Réserver');
    const request = http.expectOne('/api/reservations');
    expect(request.request.body).toEqual({ pharmacyId: 1, drugId: 2, quantity: 1 });
  });

  it('lets a patient ask for an alert when the drug is out of stock', () => {
    const { page, http, click, stocks } = open({ roles: ['PATIENT'] });
    click('Disponibilité');
    stocks(0);
    expect(page.textContent).toContain('En rupture');
    click("Créer l'alerte");
    expect(http.expectOne('/api/alerts').request.body).toEqual({ drugId: 2, city: null });
  });

  it('shows the catalogue without login, but no action', () => {
    const { page, click, stocks } = open(null);
    click('Disponibilité');
    stocks(8);
    expect(page.textContent).toContain('Connectez-vous');
    expect(page.textContent).not.toContain('Réserver');
  });
});
