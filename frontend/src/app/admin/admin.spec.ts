import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideApiConfiguration } from '../api/api-configuration';
import type { AdminReportResponse, AdminUserResponse, TripResponse } from '../api/models';
import { AdminReports } from './admin-reports';
import { AdminShell } from './admin-shell';
import { AdminTrips } from './admin-trips';
import { AdminUsers } from './admin-users';

const reporter = { id: 3, firstName: 'Hela', lastName: 'Mouakhar', email: 'hela@demo.poolup.fr' };
const sender = { id: 7, firstName: 'Paul', lastName: 'Martin', email: 'paul@demo.poolup.fr' };
const messageReport: AdminReportResponse = {
  id: 1,
  targetType: 'MESSAGE',
  targetId: 42,
  reason: 'Propos insultants',
  status: 'OPEN',
  createdAt: '2026-12-01T09:00:00Z',
  reporter,
  target: { exists: true, label: 'Message dans Paris → Lyon', content: 'Message déplacé', tripId: 5, concernedUser: sender }
};
const userReport: AdminReportResponse = {
  id: 2,
  targetType: 'USER',
  targetId: 7,
  reason: 'Ne s’est pas présenté',
  status: 'OPEN',
  createdAt: '2026-12-01T10:00:00Z',
  reporter,
  target: { exists: true, label: 'Paul Martin', concernedUser: sender }
};
const paul: AdminUserResponse = { id: 7, firstName: 'Paul', lastName: 'Martin', email: 'paul@demo.poolup.fr', role: 'USER', status: 'ACTIVE' };
const admin: AdminUserResponse = { id: 1, firstName: 'Admin', lastName: 'PoolUp', email: 'admin@demo.poolup.fr', role: 'ADMIN', status: 'ACTIVE' };

describe('Espace administration', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideApiConfiguration(''),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([
          {
            path: 'admin', component: AdminShell, children: [
              { path: 'signalements', component: AdminReports },
              { path: 'utilisateurs', component: AdminUsers },
              { path: 'trajets', component: AdminTrips }
            ]
          }
        ])
      ]
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const buttonWith = (root: HTMLElement, text: string) =>
    Array.from(root.querySelectorAll('button')).find(button => button.textContent?.includes(text));

  it('liste les signalements à traiter, supprime un message après confirmation puis résout', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/admin/signalements');
    http.expectOne(request => request.url === '/api/admin/reports' && request.params.get('status') === 'OPEN')
      .flush([messageReport, userReport]);
    harness.detectChanges();

    // Assert
    const root = harness.routeNativeElement!.parentElement!;
    expect(root.textContent).toContain('Hela Mouakhar (hela@demo.poolup.fr)');
    expect(root.textContent).toContain('Propos insultants');
    expect(root.textContent).toContain('Message déplacé');
    const cards = root.querySelectorAll('li');
    expect(buttonWith(cards[1] as HTMLElement, 'Supprimer le message')).toBeUndefined();

    // Act
    buttonWith(cards[0] as HTMLElement, 'Supprimer le message')!.click();
    harness.detectChanges();
    http.expectNone('/api/admin/messages/42');
    buttonWith(root, 'Confirmer la suppression')!.click();
    const deletion = http.expectOne('/api/admin/messages/42');
    // Assert
    expect(deletion.request.method).toBe('DELETE');
    // Act
    deletion.flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne(request => request.url === '/api/admin/reports')
      .flush([{ ...messageReport, target: { ...messageReport.target, exists: false, content: undefined } }, userReport]);
    harness.detectChanges();
    // Assert
    expect(root.textContent).toContain('Message supprimé.');

    // Act
    buttonWith(root.querySelectorAll('li')[0] as HTMLElement, 'Résoudre')!.click();
    const resolve = http.expectOne('/api/admin/reports/1/resolve');
    // Assert
    expect(resolve.request.method).toBe('POST');
    // Act
    resolve.flush({ ...messageReport, status: 'RESOLVED' });
    harness.detectChanges();
    // Assert
    expect(root.querySelectorAll('li').length).toBe(1);
    expect(root.textContent).toContain('Le signalement est résolu.');
  });

  it('filtre par statut et affiche l’erreur renvoyée par le serveur', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/admin/signalements');
    http.expectOne(request => request.url === '/api/admin/reports').flush([messageReport]);
    harness.detectChanges();
    const root = harness.routeNativeElement!.parentElement!;

    // Act
    const select = root.querySelector('select')!;
    select.value = 'RESOLVED';
    select.dispatchEvent(new Event('change'));
    http.expectOne(request => request.url === '/api/admin/reports' && request.params.get('status') === 'RESOLVED')
      .flush([{ ...userReport, status: 'RESOLVED' }]);
    harness.detectChanges();
    // Assert
    expect(root.textContent).toContain('Résolu');
    expect(buttonWith(root, 'Résoudre')).toBeUndefined();

    // Act
    select.value = 'OPEN';
    select.dispatchEvent(new Event('change'));
    http.expectOne(request => request.url === '/api/admin/reports')
      .flush([messageReport]);
    harness.detectChanges();
    buttonWith(root, 'Résoudre')!.click();
    http.expectOne('/api/admin/reports/1/resolve')
      .flush({ detail: 'Ce signalement est déjà traité.' }, { status: 409, statusText: 'Conflict' });
    harness.detectChanges();
    // Assert
    expect(root.querySelector('[role=alert]')?.textContent).toContain('Ce signalement est déjà traité.');
  });

  it('cherche un utilisateur, le suspend seulement après confirmation, et ne propose rien pour un admin', async () => {
    // Arrange
    const harness = await RouterTestingHarness.create('/admin/utilisateurs');
    http.expectOne(request => request.url === '/api/admin/users' && !request.params.has('query')).flush([admin, paul]);
    harness.detectChanges();
    const root = harness.routeNativeElement!.parentElement!;
    const cards = root.querySelectorAll('li');
    // Assert
    expect(cards[0].querySelector('button')).toBeNull();
    expect(cards[1].textContent).toContain('Actif');

    // Act
    const input = root.querySelector<HTMLInputElement>('#user-query')!;
    input.value = '  paul ';
    input.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne(request => request.url === '/api/admin/users' && request.params.get('query') === 'paul').flush([paul]);
    harness.detectChanges();

    buttonWith(root, 'Suspendre')!.click();
    harness.detectChanges();
    // Assert
    http.expectNone('/api/admin/users/7/suspend');
    expect(root.textContent).toContain('ne pourra plus se connecter');
    // Act
    buttonWith(root, 'Confirmer la suspension')!.click();
    const suspend = http.expectOne('/api/admin/users/7/suspend');
    // Assert
    expect(suspend.request.method).toBe('POST');
    // Act
    suspend.flush({ ...paul, status: 'SUSPENDED' });
    harness.detectChanges();
    // Assert
    expect(root.querySelector('li strong')?.textContent).toContain('Suspendu');
    expect(buttonWith(root, 'Réactiver')).toBeDefined();

    // Act
    buttonWith(root, 'Réactiver')!.click();
    harness.detectChanges();
    buttonWith(root, 'Confirmer la réactivation')!.click();
    http.expectOne('/api/admin/users/7/reactivate')
      .flush({ detail: 'Compte introuvable.' }, { status: 404, statusText: 'Not Found' });
    harness.detectChanges();
    // Assert
    expect(root.querySelector('[role=alert]')?.textContent).toContain('Compte introuvable.');
  });

  it('affiche tous les trajets en lecture seule', async () => {
    // Arrange
    const trip: TripResponse = {
      id: 5,
      departureCity: { id: 1, name: 'Paris' },
      arrivalCity: { id: 2, name: 'Lyon' },
      departureAt: '2099-12-04T10:00:00Z',
      driver: { id: 9, firstName: 'Nazim', lastNameInitial: 'B' },
      seatsTotal: 3,
      seatsAvailable: 1,
      seatsBooked: 2,
      status: 'OPEN'
    };
    // Act
    const harness = await RouterTestingHarness.create('/admin/trajets');
    http.expectOne('/api/admin/trips').flush([trip, { ...trip, id: 6, status: 'CANCELLED' }]);
    harness.detectChanges();
    // Assert
    const root = harness.routeNativeElement!.parentElement!;
    expect(root.textContent).toContain('Paris → Lyon');
    expect(root.textContent).toContain('Conducteur : Nazim B');
    expect(root.textContent).toContain('2 réservée(s) sur 3, 1 libre(s)');
    expect(root.textContent).toContain('Annulé');
    expect(root.querySelector('li button')).toBeNull();
  });
});
