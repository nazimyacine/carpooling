import { HttpErrorResponse } from '@angular/common/http';
import type { Driver, TripResponse } from '../api/models';

const departureFormatter = new Intl.DateTimeFormat('fr-FR', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'Europe/Paris'
});
const priceFormatter = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });

export function departureLabel(value?: string): string {
  const time = Date.parse(value ?? '');
  return Number.isFinite(time) ? departureFormatter.format(time) : 'Départ non renseigné';
}

export function priceLabel(value?: number): string {
  return value == null ? 'Prix non renseigné' : priceFormatter.format(value);
}

export function tripLabel(trip?: TripResponse): string {
  return `${trip?.departureCity?.name ?? 'Départ'} → ${trip?.arrivalCity?.name ?? 'Arrivée'}`;
}

export function driverLabel(driver?: Driver): string {
  return [driver?.firstName, driver?.lastNameInitial].filter(Boolean).join(' ') || 'Conducteur';
}

export function futureDeparture(departureAt?: string): boolean {
  return Date.parse(departureAt ?? '') > Date.now();
}

export function editableTrip(trip: TripResponse): boolean {
  return (trip.status === 'OPEN' || trip.status === 'FULL') && futureDeparture(trip.departureAt);
}

export function readPositiveId(value: string | null): number | undefined {
  const id = Number(value);
  return Number.isSafeInteger(id) && id > 0 ? id : undefined;
}

export function apiError(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) return 'Le serveur est injoignable. Réessayez dans un instant.';
    const detail: unknown = error.error?.detail;
    if (typeof detail === 'string' && detail.trim()) return detail;
  }
  return fallback;
}
