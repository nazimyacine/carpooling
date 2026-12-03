import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EMPTY, catchError, finalize, switchMap } from 'rxjs';
import type { TripResponse, UserRatingSummary } from '../api/models';
import { NotesService } from '../api/services/notes.service';
import { ReservationsService } from '../api/services/reservations.service';
import { TrajetsService } from '../api/services/trajets.service';
import { AuthService } from '../core/auth.service';
import { apiError, departureLabel, driverLabel, futureDeparture, priceLabel, readPositiveId, tripLabel } from '../core/trip-display';
import { TripMap } from '../core/trip-map';

@Component({
  selector: 'app-trip-detail',
  imports: [ReactiveFormsModule, RouterLink, TripMap],
  templateUrl: './trip-detail.html'
})
export class TripDetail {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly tripApi = inject(TrajetsService);
  private readonly notesApi = inject(NotesService);
  private readonly reservationsApi = inject(ReservationsService);
  private readonly auth = inject(AuthService);
  readonly trip = signal<TripResponse | null>(null);
  readonly rating = signal<UserRatingSummary | null>(null);
  readonly ratingUnavailable = signal(false);
  readonly loading = signal(true);
  readonly busy = signal(false);
  readonly bookingConfirmed = signal(false);
  readonly error = signal('');
  readonly bookingError = signal('');
  readonly form = new FormGroup({ seats: new FormControl<number | null>(1) });
  readonly seats = this.form.controls.seats;
  readonly ownTrip = computed(() => {
    const driverId = this.trip()?.driver?.id;
    return driverId != null && driverId === this.auth.user()?.id;
  });
  readonly tripLabel = tripLabel;
  readonly departureLabel = departureLabel;
  readonly priceLabel = priceLabel;
  readonly driverLabel = driverLabel;

  constructor() {
    this.route.paramMap.pipe(
      switchMap(params => {
        this.trip.set(null);
        this.rating.set(null);
        this.ratingUnavailable.set(false);
        this.bookingError.set('');
        this.bookingConfirmed.set(false);
        this.seats.reset(1);
        this.error.set('');
        const id = readPositiveId(params.get('id'));
        if (id === undefined) {
          this.error.set('Trajet introuvable.');
          this.loading.set(false);
          return EMPTY;
        }

        this.loading.set(true);
        return this.tripApi.getTrip({ id }).pipe(
          catchError(error => {
            this.error.set(apiError(error, 'Impossible de charger ce trajet.'));
            this.loading.set(false);
            return EMPTY;
          }),
          switchMap(trip => {
            this.trip.set(trip);
            this.loading.set(false);
            const userId = trip.driver?.id;
            if (userId == null) {
              this.ratingUnavailable.set(true);
              return EMPTY;
            }
            return this.notesApi.getUserRatingSummary({ userId }).pipe(
              catchError(() => {
                this.ratingUnavailable.set(true);
                return EMPTY;
              })
            );
          })
        );
      }),
      takeUntilDestroyed()
    ).subscribe(rating => this.rating.set(rating));
  }

  canBook(trip: TripResponse): boolean {
    return trip.id != null && trip.status === 'OPEN' && (trip.seatsAvailable ?? 0) > 0
      && futureDeparture(trip.departureAt) && !this.ownTrip();
  }

  reserve(): void {
    const trip = this.trip();
    if (!trip || trip.id == null || !this.canBook(trip) || this.busy() || this.bookingConfirmed()) return;
    const seats = this.seats.value;
    if (seats == null || !Number.isInteger(seats) || seats < 1 || seats > Math.min(8, trip.seatsAvailable ?? 0)) {
      this.bookingError.set('Choisissez un nombre de places compris dans les places disponibles.');
      return;
    }

    const tripId = trip.id;
    this.bookingError.set('');
    this.busy.set(true);
    this.reservationsApi.bookTrip({ tripId, body: { seats } }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false))
    ).subscribe({
      next: booking => {
        if (this.trip()?.id !== tripId) return;
        this.trip.set(booking.trip ?? trip);
        this.bookingConfirmed.set(true);
      },
      error: error => {
        if (this.trip()?.id !== tripId) return;
        if (error instanceof HttpErrorResponse && error.status === 409) {
          this.bookingError.set(apiError(error, 'Les places demandées ne sont plus disponibles. Vérifiez les places restantes.'));
          this.refreshTrip(tripId);
        } else {
          this.bookingError.set(apiError(error, 'Impossible de réserver ce trajet.'));
        }
      }
    });
  }

  private refreshTrip(id: number): void {
    this.tripApi.getTrip({ id }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: trip => {
        if (this.trip()?.id !== id) return;
        this.trip.set(trip);
        if ((this.seats.value ?? 0) > (trip.seatsAvailable ?? 0)) this.seats.setValue(1);
      },
      error: () => {
        if (this.trip()?.id === id) this.bookingError.update(message => `${message} Actualisez la page avant de réessayer.`);
      }
    });
  }

  // ===== LIVE CODING : modèles à copier =====

  // Sans paramètre : GET qui renvoie un texte
  testSimple(): void {
    fetch('/api/trips/live/test')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @PathVariable : la valeur est dans l'URL
  testPathVariable(): void {
    fetch('/api/trips/live/echo/42')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @RequestBody : POST avec un corps JSON
  testBody(): void {
    fetch('/api/trips/live/body', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texte: 'hello' })
    })
      .then(response => response.text())
      .then(text => alert(text));
  }
}
