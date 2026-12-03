import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { forkJoin } from 'rxjs';
import type { TripResponse } from '../api/models/trip-response';
import { ReservationsService } from '../api/services/reservations.service';
import { TrajetsService } from '../api/services/trajets.service';
import { departureLabel, tripLabel } from '../core/trip-display';

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <section class="inbox">
      <nav aria-label="Discussions de mes trajets">
        <h1>Discussions</h1>
        @if (loading()) {
          <p role="status">Chargement des trajets…</p>
        } @else if (error()) {
          <p class="error-summary" role="alert">Impossible de charger vos discussions.</p>
          <button type="button" class="logout" (click)="load()">Réessayer</button>
        } @else {
          @for (trip of trips(); track trip.id) {
            <a [routerLink]="[trip.id]" routerLinkActive="selected" ariaCurrentWhenActive="page">
              <strong>{{ tripLabel(trip) }}</strong>
              @if (trip.departureAt) {
                <time [attr.datetime]="trip.departureAt">{{ departureLabel(trip.departureAt) }}</time>
              }
            </a>
          } @empty {
            <p>Vos trajets et réservations confirmées apparaîtront ici.</p>
          }
        }
      </nav>
      <router-outlet />
    </section>
    <div class="live-test" style="margin-top: 2rem; font-size: .75rem; opacity: .6;">
      Test
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testSimple()">simple</button>
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testPathVariable()">path variable</button>
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testBody()">body</button>
    </div>
  `,
  styles: `
    :host { display: block; max-width: 1280px; margin: 40px auto; padding: 0 24px; }
    .inbox { display: grid; grid-template-columns: minmax(210px, 280px) minmax(0, 1fr); gap: 20px; align-items: start; }
    router-outlet { display: none; }
    nav { padding: 20px; background: white; border: 1px solid #e0e7e1; border-radius: 14px; }
    h1 { margin: 0 0 16px; font-size: 24px; letter-spacing: -.5px; }
    nav a { display: grid; gap: 5px; padding: 12px 10px; text-decoration: none; border-radius: 8px; }
    nav a:hover, nav a.selected { background: #e9f4ed; }
    time, nav p { color: #536e64; font-size: 14px; }
    @media (max-width: 760px) { .inbox { grid-template-columns: 1fr; gap: 12px; } :host { margin: 20px auto; padding: 0 12px; } }
  `,
})
export class ChatInbox {
  private readonly tripsApi = inject(TrajetsService);
  private readonly bookingsApi = inject(ReservationsService);
  private readonly destroyRef = inject(DestroyRef);

  readonly tripLabel = tripLabel;
  readonly departureLabel = departureLabel;
  readonly trips = signal<TripResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal(false);

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set(false);
    forkJoin({
      driverTrips: this.tripsApi.listMyTrips(),
      bookings: this.bookingsApi.listMyBookings(),
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: ({ driverTrips, bookings }) => {
        const trips = new Map<number, TripResponse>();
        for (const trip of driverTrips) {
          if (trip.id != null) trips.set(trip.id, trip);
        }
        for (const booking of bookings) {
          if (booking.status === 'CONFIRMED' && booking.trip?.id != null) {
            trips.set(booking.trip.id, booking.trip);
          }
        }
        this.trips.set([...trips.values()].sort(
          (a, b) => (b.departureAt ?? '').localeCompare(a.departureAt ?? ''),
        ));
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.error.set(true);
      },
    });
  }

  // ===== LIVE CODING : modèles à copier =====

  // Sans paramètre : GET qui renvoie un texte
  testSimple(): void {
    fetch('/api/trips/live/chat/test')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @PathVariable : la valeur est dans l'URL
  testPathVariable(): void {
    fetch('/api/trips/live/chat/echo/42')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @RequestBody : POST avec un corps JSON
  testBody(): void {
    fetch('/api/trips/live/chat/body', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texte: 'hello' })
    })
      .then(response => response.text())
      .then(text => alert(text));
  }
}
