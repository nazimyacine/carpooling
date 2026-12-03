import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EMPTY, catchError, finalize, switchMap } from 'rxjs';
import type { CityResponse, TripRequest, TripResponse } from '../api/models';
import { TrajetsService } from '../api/services/trajets.service';
import { VillesService } from '../api/services/villes.service';
import { AuthService } from '../core/auth.service';
import { apiError, editableTrip, readPositiveId } from '../core/trip-display';
import { TripMap } from '../core/trip-map';

function localInputDate(value?: string): string {
  const time = Date.parse(value ?? '');
  if (!Number.isFinite(time)) return '';
  const date = new Date(time);
  return new Date(time - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 19);
}

function fieldErrors(error: unknown): string[] {
  if (!(error instanceof HttpErrorResponse)) return [];
  const errors: unknown = error.error?.errors;
  if (!errors || typeof errors !== 'object') return [];
  return Object.values(errors).filter((value): value is string => typeof value === 'string');
}

@Component({
  selector: 'app-driver-trip-form',
  imports: [ReactiveFormsModule, RouterLink, TripMap],
  templateUrl: './driver-trip-form.html'
})
export class DriverTripForm {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly tripApi = inject(TrajetsService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly original = signal<TripResponse | null>(null);
  readonly tripId = signal<number | undefined>(undefined);
  readonly editing = signal(false);
  readonly cities = signal<CityResponse[]>([]);
  readonly citiesLoading = signal(true);
  readonly tripLoading = signal(false);
  readonly loadError = signal('');
  readonly citiesError = signal('');
  readonly errors = signal<string[]>([]);
  readonly busy = signal(false);
  readonly form = new FormGroup({
    departureCityId: new FormControl<number | null>(null),
    arrivalCityId: new FormControl<number | null>(null),
    meetingPoint: new FormControl('', { nonNullable: true }),
    departureAt: new FormControl('', { nonNullable: true }),
    seatsTotal: new FormControl<number | null>(1),
    pricePerSeat: new FormControl<number | null>(null),
    description: new FormControl('', { nonNullable: true })
  });
  private readonly formValues = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  readonly preview = computed<TripResponse[]>(() => {
    const { departureCityId, arrivalCityId } = this.formValues();
    const cities = this.cities();
    const departureCity = cities.find(city => city.id === departureCityId);
    const arrivalCity = cities.find(city => city.id === arrivalCityId);
    return departureCity || arrivalCity ? [{ departureCity, arrivalCity }] : [];
  });

  constructor() {
    inject(VillesService).listCities().pipe(
      takeUntilDestroyed(),
      finalize(() => this.citiesLoading.set(false))
    ).subscribe({
      next: cities => this.cities.set(cities.filter(city => city.id != null)),
      error: error => this.citiesError.set(apiError(error, 'Impossible de charger les villes.'))
    });

    this.route.paramMap.pipe(
      switchMap(params => {
        const rawId = params.get('id');
        const id = readPositiveId(rawId);
        this.editing.set(rawId !== null);
        this.tripId.set(id);
        this.loadError.set('');
        this.errors.set([]);
        this.original.set(null);
        this.tripLoading.set(false);
        if (rawId === null) return EMPTY;
        if (id === undefined) {
          this.loadError.set('Trajet introuvable.');
          return EMPTY;
        }

        this.tripLoading.set(true);
        return this.tripApi.getTrip({ id }).pipe(
          catchError(error => {
            this.loadError.set(apiError(error, 'Impossible de charger ce trajet.'));
            return EMPTY;
          }),
          finalize(() => this.tripLoading.set(false))
        );
      }),
      takeUntilDestroyed()
    ).subscribe(trip => {
      if (trip.driver?.id == null || trip.driver.id !== this.auth.user()?.id || !editableTrip(trip)) {
        this.loadError.set('Vous ne pouvez pas modifier ce trajet.');
        return;
      }

      this.original.set(trip);
      this.form.reset({
        departureCityId: trip.departureCity?.id ?? null,
        arrivalCityId: trip.arrivalCity?.id ?? null,
        meetingPoint: trip.meetingPoint ?? '',
        departureAt: localInputDate(trip.departureAt),
        seatsTotal: trip.seatsTotal ?? null,
        pricePerSeat: trip.pricePerSeat ?? null,
        description: trip.description ?? ''
      });
    });
  }

  save(): void {
    if (this.busy() || this.citiesLoading() || this.tripLoading() || this.loadError() || this.citiesError()) return;
    const value = this.form.getRawValue();
    const originalDate = this.original()?.departureAt;
    const originalLocalDate = localInputDate(originalDate);
    const unchangedDate = originalDate
      && (value.departureAt === originalLocalDate || value.departureAt + ':00' === originalLocalDate);
    const departureTime = Date.parse(unchangedDate ? originalDate : value.departureAt);
    const { departureCityId, arrivalCityId, seatsTotal, pricePerSeat } = value;
    const meetingPoint = value.meetingPoint.trim();
    const description = value.description.trim();
    const errors: string[] = [];
    if (!departureCityId || !arrivalCityId) errors.push('Choisissez les deux villes.');
    else if (departureCityId === arrivalCityId) errors.push('Choisissez deux villes différentes.');
    if (!meetingPoint || meetingPoint.length > 500) errors.push('Saisissez un point de rendez-vous de 1 à 500 caractères.');
    const localDate = Number.isFinite(departureTime) ? localInputDate(new Date(departureTime).toISOString()) : '';
    if (!(departureTime > Date.now()) || (localDate !== value.departureAt && localDate !== value.departureAt + ':00')) {
      errors.push('Choisissez une date et une heure de départ valides dans le futur.');
    }
    if (seatsTotal == null || !Number.isInteger(seatsTotal) || seatsTotal < 1 || seatsTotal > 8) {
      errors.push('Indiquez un nombre entier de places entre 1 et 8.');
    }
    if (pricePerSeat == null || !Number.isFinite(pricePerSeat) || pricePerSeat < 0.01 || pricePerSeat > 99_999_999.99
      || pricePerSeat !== Math.round(pricePerSeat * 100) / 100) {
      errors.push('Indiquez un prix positif avec au plus deux décimales.');
    }
    if (description.length > 2000) errors.push('Limitez le message à 2 000 caractères.');
    this.errors.set(errors);
    if (errors.length || departureCityId == null || arrivalCityId == null || seatsTotal == null || pricePerSeat == null) return;

    const id = this.tripId();
    const body: TripRequest = {
      departureCityId, arrivalCityId, meetingPoint,
      departureAt: unchangedDate ? originalDate : new Date(departureTime).toISOString(),
      seatsTotal, pricePerSeat, description: description || undefined
    };
    this.busy.set(true);
    const request = id == null ? this.tripApi.publishTrip({ body }) : this.tripApi.updateTrip({ id, body });
    request.pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false))
    ).subscribe({
      next: () => {
        if (this.tripId() === id) void this.router.navigate(['/driver']);
      },
      error: error => {
        if (this.tripId() === id) {
          this.errors.set([apiError(error, 'Impossible d’enregistrer ce trajet.'), ...fieldErrors(error)]);
        }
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
