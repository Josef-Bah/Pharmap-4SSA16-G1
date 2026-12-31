import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Auth } from '../auth/auth';
import { StockPage } from './stock-page';

const ITEM = { id: 9, pharmacyId: 1, drugId: 2, quantity: 10, reservedQuantity: 2, available: 8, lowStockThreshold: 5, level: 'AVAILABLE' };
const SUMMARY = { references: 1, availableUnits: 8, reservedUnits: 2, lowStock: 0, outOfStock: 0 };

function open(managed: number[], admin = false) {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(), provideHttpClientTesting(),
      { provide: Auth, useValue: { isAdmin: () => admin, canManage: (id: number) => managed.includes(id) } },
    ],
  });
  const fixture = TestBed.createComponent(StockPage);
  const http = TestBed.inject(HttpTestingController);
  http.expectOne('/api/pharmacies').flush([{ id: 1, name: 'Lafayette', city: 'Tunis' }, { id: 2, name: 'Sousse', city: 'Sousse' }]);
  http.expectOne('/api/drugs').flush([{ id: 2, brandName: 'Panadol', dosage: '500 mg' }]);
  const stock = () => {
    http.expectOne('/api/stocks/pharmacy/1').flush([ITEM]);
    http.expectOne('/api/stocks/pharmacy/1/summary').flush(SUMMARY);
    fixture.detectChanges();
  };
  return { fixture, http, stock, page: fixture.nativeElement as HTMLElement };
}

describe('StockPage', () => {
  it('shows a pharmacist only their own pharmacy, without delete', () => {
    const { page, stock } = open([1]);
    stock();
    expect(page.textContent).toContain('Panadol 500 mg');
    expect(page.textContent).toContain('Lafayette');
    expect(page.textContent).not.toContain('Sousse');
    expect(page.textContent).not.toContain('Supprimer');
  });

  it('saves a quantity then reloads the stock', async () => {
    const { fixture, page, http, stock } = open([1]);
    stock();
    await fixture.whenStable();
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    const request = http.expectOne('/api/stocks/1/2');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ quantity: 20, lowStockThreshold: 5 });
    request.flush(ITEM);
    stock();
    expect(page.textContent).toContain('Stock enregistré');
  });

  it('asks stock-service nothing for someone who manages no pharmacy', () => {
    const { fixture, page, http } = open([]);
    fixture.detectChanges();
    http.verify();
    expect(page.textContent).toContain('réservée');
  });
});
