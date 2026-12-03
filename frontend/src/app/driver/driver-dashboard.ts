import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import type { TripResponse } from '../api/models';
import { TrajetsService } from '../api/services/trajets.service';
import { apiError, departureLabel, editableTrip, priceLabel, tripLabel } from '../core/trip-display';
import { RatePassengers } from '../ratings/rate-passengers';

@Component({
  selector: 'app-driver-dashboard',
  imports: [RouterLink, RatePassengers],
  templateUrl: './driver-dashboard.html'
})
export class DriverDashboard {
  private readonly api = inject(TrajetsService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly trips = signal<TripResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly feedback = signal('');
  readonly confirming = signal<number | null>(null);
  readonly busy = signal(false);
  readonly groups = computed(() => {
    const trips = this.trips();
    return [
      { title: 'À venir', items: trips.filter(editableTrip), empty: 'Aucun trajet à venir.' },
      { title: 'Passés', items: trips.filter(trip => trip.status !== 'CANCELLED' && !editableTrip(trip)).reverse(), empty: 'Aucun trajet passé.' },
      { title: 'Annulés', items: trips.filter(trip => trip.status === 'CANCELLED').reverse(), empty: 'Aucun trajet annulé.' }
    ];
  });
  readonly tripLabel = tripLabel;
  readonly departureLabel = departureLabel;
  readonly priceLabel = priceLabel;
  readonly editable = editableTrip;

  constructor() {
    this.api.listMyTrips().pipe(
      takeUntilDestroyed(),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: trips => this.trips.set(trips),
      error: error => this.error.set(apiError(error, 'Impossible de charger vos trajets.'))
    });
  }

  statusLabel(trip: TripResponse): string {
    switch (trip.status) {
      case 'OPEN': return this.editable(trip) ? 'Ouvert' : 'Parti';
      case 'FULL': return this.editable(trip) ? 'Complet' : 'Parti';
      case 'COMPLETED': return 'Terminé';
      case 'CANCELLED': return 'Annulé';
      default: return 'Statut indisponible';
    }
  }

  cancel(trip: TripResponse): void {
    if (trip.id == null || this.confirming() !== trip.id || this.busy()) return;
    if (!this.editable(trip)) {
      this.confirming.set(null);
      this.error.set('Ce trajet ne peut plus être annulé.');
      return;
    }

    const id = trip.id;
    this.busy.set(true);
    this.error.set('');
    this.feedback.set('');
    this.api.cancelTrip({ id }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false))
    ).subscribe({
      next: updated => {
        this.trips.update(trips => trips.map(item => item.id === id ? updated : item));
        this.confirming.set(null);
        this.feedback.set('Le trajet a été annulé.');
      },
      error: error => {
        this.confirming.set(null);
        this.error.set(apiError(error, 'Impossible d’annuler ce trajet.'));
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
