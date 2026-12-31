import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { LoadBalancingPage } from './load-balancing';

const tick = () => new Promise((resolve) => setTimeout(resolve));

describe('LoadBalancingPage', () => {
  it('counts the answers of each instance, using only gateway URLs', async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(LoadBalancingPage);
    fixture.detectChanges();
    http.expectOne('/api/pharmacies').flush([]);
    http.expectOne('/api/drugs').flush([{ id: 1, brandName: 'D', dosage: '1 g' }]);
    await tick();

    const page = fixture.componentInstance as unknown as {
      count: { set(n: number): void };
      stats(): { instance: string; count: number }[];
      run(): Promise<void>;
    };
    page.count.set(3);
    const done = page.run();
    for (const instance of ['stock-service:8083', 'stock-service:8087', 'stock-service:8083']) {
      http.expectOne('/api/stocks?drugId=1').flush([], { headers: { 'X-Stock-Instance': instance } });
      await tick();
    }
    await done;

    expect(page.stats().map((s) => [s.instance, s.count])).toEqual([
      ['stock-service:8083', 2],
      ['stock-service:8087', 1],
    ]);
    http.verify();
  });
});
