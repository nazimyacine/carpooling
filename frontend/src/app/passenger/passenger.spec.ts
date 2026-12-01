import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideApiConfiguration } from '../api/api-configuration';
import type { TripResponse } from '../api/models';
import { MyBookings } from './my-bookings';
import { TripDetail } from './trip-detail';
import { TripMap } from '../core/trip-map';
import { TripSearch } from './trip-search';

@Component({ selector: 'app-trip-map', template: '<p>{{ trips().length }} trajet(s) sur la carte</p>' })
class MapStub {
  readonly trips = input.required<readonly TripResponse[]>();
}

const paris = { id: 1, name: 'Paris', latitude: 48.86, longitude: 2.35 };
const lille = { id: 2, name: 'Lille', latitude: 50.63, longitude: 3.06 };
const trip: TripResponse = {
  id: 10,
  departureCity: paris,
  arrivalCity: lille,
  departureAt: '2099-12-04T10:00:00Z',
  driver: { id: 20, firstName: 'Karim', lastNameInitial: 'B.', carModel: 'Peugeot 208' },
  seatsTotal: 3,
  seatsAvailable: 1,
  pricePerSeat: 18,
  status: 'OPEN'
};

describe('Espace passager', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideApiConfiguration(''),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'passenger', component: TripSearch },
          { path: 'passenger/trajets/:id', component: TripDetail },
          { path: 'passenger/reservations', component: MyBookings }
        ])
      ]
    });
    for (const component of [TripSearch, TripDetail]) {
      TestBed.overrideComponent(component, { remove: { imports: [TripMap] }, add: { imports: [MapStub] } });
    }
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('charges les villes et transmet les trois filtres à la recherche, puis affiche liste et carte', async () => {
    const harness = await RouterTestingHarness.create('/passenger');
    http.expectOne('/api/cities').flush([paris, lille]);
    http.expectOne('/api/trips').flush([]);
    harness.detectChanges();

    const root = harness.routeNativeElement!;
    expect(root.querySelector('#departure')?.textContent).toContain('Paris');
    const page = harness.routeDebugElement!.componentInstance as TripSearch;
    page.form.setValue({ departureCityId: 1, arrivalCityId: 2, date: '2099-12-04' });
    root.querySelector('form')?.dispatchEvent(new Event('submit'));
    await harness.fixture.whenStable();
    const search = http.expectOne(request => request.url === '/api/trips');
    expect(search.request.params.get('departureCityId')).toBe('1');
    expect(search.request.params.get('arrivalCityId')).toBe('2');
    expect(search.request.params.get('date')).toBe('2099-12-04');
    search.flush([trip]);
    harness.detectChanges();
    expect(root.textContent).toContain('Paris → Lille');
    expect(root.querySelector('app-trip-map')?.textContent).toContain('1 trajet');
  });

  it('affiche la note et le conflit sur la dernière place, puis actualise la disponibilité', async () => {
    const harness = await RouterTestingHarness.create('/passenger/trajets/10');
    http.expectOne('/api/trips/10').flush(trip);
    http.expectOne('/api/users/20/ratings').flush({ averageScore: 4.5, totalRatings: 2 });
    harness.detectChanges();

    const root = harness.routeNativeElement!;
    expect(root.textContent).toContain('Peugeot 208');
    expect(root.textContent).toContain('4.5 / 5');
    root.querySelector('form')?.dispatchEvent(new Event('submit'));
    const request = http.expectOne('/api/trips/10/bookings');
    expect(request.request.body).toEqual({ seats: 1 });
    request.flush({ detail: 'Plus assez de places disponibles sur ce trajet.' }, { status: 409, statusText: 'Conflict' });
    http.expectOne('/api/trips/10').flush({ ...trip, seatsAvailable: 0, status: 'FULL' });
    harness.detectChanges();
    expect(root.querySelector('[role=alert]')?.textContent).toContain('Plus assez de places');
    expect(root.textContent).toContain('Ce trajet est complet.');
    expect(root.querySelector('button[type=submit]')).toBeNull();
  });

  it('distingue les trois groupes et déplace une réservation dans les annulées', async () => {
    const harness = await RouterTestingHarness.create('/passenger/reservations');
    const confirmed = { id: 31, seats: 1, status: 'CONFIRMED', trip };
    http.expectOne('/api/bookings/mine').flush([
      confirmed,
      { id: 32, seats: 2, status: 'CONFIRMED', trip: { ...trip, departureAt: '2000-01-01T10:00:00Z' } },
      { id: 33, seats: 1, status: 'CANCELLED', trip: { ...trip, status: 'CANCELLED' } }
    ]);
    harness.detectChanges();

    const root = harness.routeNativeElement!;
    const groups = root.querySelectorAll('section');
    expect(Array.from(groups, section => section.querySelector('h2')?.textContent)).toEqual(['À venir', 'Passées', 'Annulées']);
    expect(groups[2].textContent).toContain('Annulée par le conducteur');
    groups[0].querySelector('button')?.click();
    const cancel = http.expectOne('/api/bookings/31/cancel');
    expect(cancel.request.method).toBe('POST');
    cancel.flush({ ...confirmed, status: 'CANCELLED' });
    harness.detectChanges();
    expect(groups[0].textContent).toContain('Aucune réservation à venir');
    expect(groups[2].querySelectorAll('li')).toHaveLength(2);
  });
});
