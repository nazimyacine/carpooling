import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EMPTY, Subject, catchError, combineLatest, startWith, switchMap } from 'rxjs';
import type { CityResponse, TripResponse } from '../api/models';
import { TrajetsService } from '../api/services/trajets.service';
import { VillesService } from '../api/services/villes.service';
import { apiError, departureLabel, driverLabel, priceLabel, readPositiveId, tripLabel } from '../core/trip-display';
import { TripMap } from '../core/trip-map';

@Component({
  selector: 'app-trip-search',
  imports: [ReactiveFormsModule, RouterLink, TripMap],
  templateUrl: './trip-search.html'
})
export class TripSearch {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly tripApi = inject(TrajetsService);
  private readonly retry = new Subject<void>();
  readonly cities = signal<CityResponse[]>([]);
  readonly trips = signal<TripResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly citiesError = signal('');
  readonly form = new FormGroup({
    departureCityId: new FormControl<number | null>(null),
    arrivalCityId: new FormControl<number | null>(null),
    date: new FormControl('', { nonNullable: true })
  });
  readonly tripLabel = tripLabel;
  readonly departureLabel = departureLabel;
  readonly priceLabel = priceLabel;
  readonly driverLabel = driverLabel;

  constructor() {
    inject(VillesService).listCities().pipe(takeUntilDestroyed()).subscribe({
      next: cities => this.cities.set(cities),
      error: error => this.citiesError.set(apiError(error, 'Impossible de charger la liste des villes.'))
    });

    combineLatest([this.route.queryParamMap, this.retry.pipe(startWith(undefined))]).pipe(
      switchMap(([query]) => {
        const departureCityId = readPositiveId(query.get('departureCityId'));
        const arrivalCityId = readPositiveId(query.get('arrivalCityId'));
        const rawDate = query.get('date') ?? '';
        const date = /^\d{4}-\d{2}-\d{2}$/.test(rawDate) ? rawDate : '';
        this.form.setValue({ departureCityId: departureCityId ?? null, arrivalCityId: arrivalCityId ?? null, date });
        this.loading.set(true);
        this.error.set('');
        return this.tripApi.searchTrips({ departureCityId, arrivalCityId, date: date || undefined }).pipe(
          catchError(error => {
            this.error.set(apiError(error, 'Impossible de charger les trajets.'));
            this.loading.set(false);
            return EMPTY;
          })
        );
      }),
      takeUntilDestroyed()
    ).subscribe(trips => {
      this.trips.set(trips);
      this.loading.set(false);
    });
  }

  search(): void {
    const { date, ...cities } = this.form.getRawValue();
    void this.router.navigate([], { relativeTo: this.route, queryParams: { ...cities, date: date || null } })
      .then(changed => { if (!changed) this.retry.next(); });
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
