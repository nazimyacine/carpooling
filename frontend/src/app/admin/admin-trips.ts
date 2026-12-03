import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import type { TripResponse } from '../api/models';
import { AdministrationService } from '../api/services/administration.service';
import { apiError, departureLabel, driverLabel, tripLabel } from '../core/trip-display';

/** Read-only list: hiding a trip is out of scope (see docs/limites.md). */
@Component({
  selector: 'app-admin-trips',
  template: `
    <h1>Trajets</h1>
    <p class="muted">Tous les trajets, quel que soit leur statut. Liste en lecture seule.</p>
    @if (error()) { <p class="error-summary" role="alert">{{ error() }}</p> }
    @if (loading()) {
      <p role="status">Chargement des trajets…</p>
    } @else {
      <ul class="workspace-list">
        @for (trip of trips(); track trip.id) {
          <li class="workspace-card">
            <div class="result-card">
              <div>
                <h3>{{ tripLabel(trip) }}</h3>
                <p>{{ departureLabel(trip.departureAt) }} · Conducteur : {{ driverLabel(trip.driver) }}</p>
                <p>Places : {{ trip.seatsBooked ?? '—' }} réservée(s) sur {{ trip.seatsTotal ?? '—' }}, {{ trip.seatsAvailable ?? '—' }} libre(s)</p>
              </div>
              <div class="result-meta">
                <strong [class.status-cancelled]="trip.status === 'CANCELLED'">{{ statusLabel(trip) }}</strong>
              </div>
            </div>
          </li>
        }
      </ul>
      @if (!trips().length) { <p>Aucun trajet.</p> }
    }
    <div class="live-test" style="margin-top: 2rem; font-size: .75rem; opacity: .6;">
      Test
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testSimple()">simple</button>
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testPathVariable()">path variable</button>
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testBody()">body</button>
    </div>
  `
})
export class AdminTrips {
  private readonly api = inject(AdministrationService);
  readonly trips = signal<TripResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly tripLabel = tripLabel;
  readonly departureLabel = departureLabel;
  readonly driverLabel = driverLabel;

  constructor() {
    this.api.listAllTrips().pipe(
      takeUntilDestroyed(),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: trips => this.trips.set(trips),
      error: error => this.error.set(apiError(error, 'Impossible de charger les trajets.'))
    });
  }

  statusLabel(trip: TripResponse): string {
    switch (trip.status) {
      case 'OPEN': return 'Ouvert';
      case 'FULL': return 'Complet';
      case 'COMPLETED': return 'Terminé';
      case 'CANCELLED': return 'Annulé';
      default: return 'Statut indisponible';
    }
  }

  // ===== LIVE CODING : modèles à copier =====

  // Sans paramètre : GET qui renvoie un texte
  testSimple(): void {
    fetch('/api/admin/live/test')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @PathVariable : la valeur est dans l'URL
  testPathVariable(): void {
    fetch('/api/admin/live/echo/42')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @RequestBody : POST avec un corps JSON
  testBody(): void {
    fetch('/api/admin/live/body', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texte: 'hello' })
    })
      .then(response => response.text())
      .then(text => alert(text));
  }
}
