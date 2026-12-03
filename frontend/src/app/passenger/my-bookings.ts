import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import type { BookingResponse } from '../api/models';
import { ReservationsService } from '../api/services/reservations.service';
import { apiError, departureLabel, driverLabel, futureDeparture, tripLabel } from '../core/trip-display';
import { RateDriver } from '../ratings/rate-driver';

function cancelled(booking: BookingResponse): boolean {
  return booking.status === 'CANCELLED' || booking.trip?.status === 'CANCELLED';
}

function upcoming(booking: BookingResponse): boolean {
  return !cancelled(booking) && booking.trip?.status !== 'COMPLETED' && futureDeparture(booking.trip?.departureAt);
}

@Component({
  selector: 'app-my-bookings',
  imports: [RouterLink, RateDriver],
  templateUrl: './my-bookings.html'
})
export class MyBookings {
  private readonly api = inject(ReservationsService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly bookings = signal<BookingResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly cancelling = signal<number | null>(null);
  readonly feedback = signal('');
  readonly groups = computed(() => {
    const bookings = this.bookings();
    return [
      { title: 'À venir', items: bookings.filter(upcoming), empty: 'Aucune réservation à venir.' },
      { title: 'Passées', items: bookings.filter(booking => !cancelled(booking) && !upcoming(booking)), empty: 'Aucune réservation passée.' },
      { title: 'Annulées', items: bookings.filter(cancelled), empty: 'Aucune réservation annulée.' }
    ];
  });
  readonly departureLabel = departureLabel;
  readonly tripLabel = tripLabel;
  readonly driverLabel = driverLabel;
  readonly upcoming = upcoming;

  constructor() {
    this.api.listMyBookings().pipe(
      takeUntilDestroyed(),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: bookings => this.bookings.set(bookings),
      error: error => this.error.set(apiError(error, 'Impossible de charger vos réservations.'))
    });
  }

  cancel(booking: BookingResponse): void {
    if (booking.id == null || this.cancelling() != null || !upcoming(booking)) return;
    const id = booking.id;
    this.cancelling.set(id);
    this.error.set('');
    this.feedback.set('');
    this.api.cancelBooking({ id }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.cancelling.set(null))
    ).subscribe({
      next: updated => {
        this.bookings.update(bookings => bookings.map(item => item.id === id ? updated : item));
        this.feedback.set('Votre réservation a été annulée.');
      },
      error: error => this.error.set(apiError(error, 'Impossible d’annuler cette réservation.'))
    });
  }

  // ===== LIVE CODING : modèles à copier =====

  // Sans paramètre : GET qui renvoie un texte
  testSimple(): void {
    fetch('/api/live/bookings/test')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @PathVariable : la valeur est dans l'URL
  testPathVariable(): void {
    fetch('/api/live/bookings/echo/42')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @RequestBody : POST avec un corps JSON
  testBody(): void {
    fetch('/api/live/bookings/body', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texte: 'hello' })
    })
      .then(response => response.text())
      .then(text => alert(text));
  }
}
