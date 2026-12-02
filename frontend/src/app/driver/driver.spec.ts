import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideApiConfiguration } from '../api/api-configuration';
import type { TripResponse } from '../api/models';
import { AuthService } from '../core/auth.service';
import { TripMap } from '../core/trip-map';
import { DriverDashboard } from './driver-dashboard';
import { DriverTripForm } from './driver-trip-form';

@Component({ selector: 'app-trip-map', template: '' })
class MapStub {
  readonly trips = input.required<readonly TripResponse[]>();
}

const paris = { id: 1, name: 'Paris' };
const lille = { id: 2, name: 'Lille' };
const trip: TripResponse = {
  id: 10,
  departureCity: paris,
  arrivalCity: lille,
  meetingPoint: 'Gare du Nord',
  departureAt: '2099-12-04T10:00:30Z',
  driver: { id: 20 },
  seatsTotal: 3,
  seatsAvailable: 1,
  seatsBooked: 2,
  pricePerSeat: 18,
  status: 'OPEN'
};

describe('Espace conducteur', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideApiConfiguration(''),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          { path: 'driver', component: DriverDashboard },
          { path: 'driver/publier', component: DriverTripForm },
          { path: 'driver/trajets/:id/modifier', component: DriverTripForm }
        ])
      ]
    });
    TestBed.overrideComponent(DriverTripForm, { remove: { imports: [TripMap] }, add: { imports: [MapStub] } });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).user.set({ id: 20 });
  });

  afterEach(() => http.verify());

  it('affiche les places et les statuts, et annule un trajet seulement après confirmation', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/driver');
    http.expectOne('/api/trips/mine').flush([
      trip,
      { ...trip, id: 11, status: 'COMPLETED', departureAt: '2000-01-01T10:00:00Z' }
    ]);
    harness.detectChanges();
    http.expectOne('/api/trips/11/rating-candidates').flush([{ userId: 35, firstName: 'Léa', lastNameInitial: 'D' }]);
    http.expectNone('/api/trips/10/rating-candidates');
    harness.detectChanges();

    // Assert
    const root = harness.routeNativeElement!;
    expect(root.textContent).toContain('Places restantes : 1 sur 3');
    const groups = root.querySelectorAll('section');
    expect(groups[0].textContent).toContain('Ouvert');
    expect(groups[1].textContent).toContain('Terminé');
    expect(groups[1].querySelector('button')?.textContent).toContain('Noter les passagers');
    expect(groups[1].querySelector('button')?.disabled).toBe(false);
    // Act
    groups[0].querySelector('button')?.click();
    harness.detectChanges();
    // Assert
    http.expectNone('/api/trips/10/cancel');
    expect(root.textContent).toContain('Toutes les réservations associées seront annulées.');
    // Act
    const buttons = Array.from(root.querySelectorAll('button'));
    buttons.find(button => button.textContent?.includes('Confirmer l’annulation'))?.click();
    // Assert
    const request = http.expectOne('/api/trips/10/cancel');
    expect(request.request.method).toBe('POST');
    // Act
    request.flush({ ...trip, status: 'CANCELLED' });
    harness.detectChanges();
    // Assert
    expect(groups[0].textContent).toContain('Aucun trajet à venir');
    expect(groups[2].querySelector('strong')?.textContent).toContain('Annulé');
  });

  it('permet au conducteur de noter un passager proposé et retire son action après succès', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/driver');
    http.expectOne('/api/trips/mine').flush([
      { ...trip, status: 'COMPLETED', departureAt: '2000-01-01T10:00:00Z' },
    ]);
    harness.detectChanges();
    http.expectOne('/api/trips/10/rating-candidates').flush([{ userId: 35, firstName: 'Léa', lastNameInitial: 'D' }]);
    harness.detectChanges();

    const root = harness.routeNativeElement!;
    const action = root.querySelector('app-rate-passengers')!;
    // Act
    action.querySelector('button')!.click();
    harness.detectChanges();
    action.querySelector<HTMLButtonElement>('.candidates button')!.click();
    harness.detectChanges();
    const score = action.querySelector('select')!;
    score.selectedIndex = 4;
    score.dispatchEvent(new Event('change'));
    const comment = action.querySelector('textarea')!;
    comment.value = 'Merci pour le trajet.';
    comment.dispatchEvent(new Event('input'));
    action.querySelector('form')?.dispatchEvent(new Event('submit'));

    // Assert
    const request = http.expectOne('/api/trips/10/ratings');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ ratedUserId: 35, score: 4, comment: 'Merci pour le trajet.' });
    // Act
    request.flush({ id: 1, raterId: 20, ratedId: 35, score: 4 });
    harness.detectChanges();
    // Assert
    expect(action.textContent).toContain('Note enregistrée.');
    expect(action.textContent).not.toContain('Noter les passagers');
  });

  it('bloque une publication invalide puis envoie un trajet valide au serveur', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/driver/publier');
    http.expectOne('/api/cities').flush([paris, lille]);
    harness.detectChanges();
    const page = harness.routeDebugElement!.componentInstance as DriverTripForm;
    const root = harness.routeNativeElement!;
    const submit = () => root.querySelector('form')?.dispatchEvent(new Event('submit'));

    // Act
    page.form.patchValue({
      departureCityId: 1, arrivalCityId: 1, meetingPoint: 'Gare du Nord',
      departureAt: '2000-01-01T09:00', seatsTotal: 9, pricePerSeat: 0
    });
    submit();
    harness.detectChanges();
    // Assert
    const errors = root.querySelector('[role=alert]')?.textContent;
    expect(errors).toContain('deux villes différentes');
    expect(errors).toContain('dans le futur');
    expect(errors).toContain('entre 1 et 8');
    expect(errors).toContain('prix positif');
    http.expectNone('/api/trips');

    // Act
    page.form.patchValue({ arrivalCityId: 2, departureAt: '2099-12-04T10:00', seatsTotal: 3, pricePerSeat: 18 });
    submit();
    // Assert
    const request = http.expectOne('/api/trips');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toMatchObject({
      departureCityId: 1, arrivalCityId: 2, meetingPoint: 'Gare du Nord',
      departureAt: new Date('2099-12-04T10:00').toISOString(), seatsTotal: 3, pricePerSeat: 18
    });
    // Act
    request.flush(trip);
    await harness.fixture.whenStable();
    http.expectOne('/api/trips/mine').flush([trip]);
  });

  it('préremplit le formulaire et affiche le conflit si des places sont déjà réservées', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/driver/trajets/10/modifier');
    http.expectOne('/api/cities').flush([paris, lille]);
    http.expectOne('/api/trips/10').flush(trip);
    harness.detectChanges();
    const page = harness.routeDebugElement!.componentInstance as DriverTripForm;
    const root = harness.routeNativeElement!;
    // Assert
    expect(root.textContent).toContain('Modifier le trajet');
    expect(page.form.controls.seatsTotal.value).toBe(3);
    // Arrange
    page.form.controls.seatsTotal.setValue(1);

    // Act
    root.querySelector('form')?.dispatchEvent(new Event('submit'));
    // Assert
    const request = http.expectOne('/api/trips/10');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toMatchObject({ seatsTotal: 1, departureAt: trip.departureAt });
    // Act
    request.flush({ detail: '2 place(s) sont déjà réservées.' }, { status: 409, statusText: 'Conflict' });
    harness.detectChanges();
    // Assert
    expect(root.querySelector('[role=alert]')?.textContent).toContain('2 place(s) sont déjà réservées.');
    expect(root.querySelector('form')).not.toBeNull();
  });
});
