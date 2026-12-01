import { Component, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NotesService } from '../api/services/notes.service';
import { AuthService } from '../core/auth.service';
import { RatingForm } from './rating-form';

@Component({
  selector: 'app-rate-driver',
  imports: [RatingForm],
  template: `
    @if (saved()) {
      <p role="status">Note enregistrée.</p>
    } @else if (eligible()) {
      @if (open()) {
        <app-rating-form [tripId]="tripId()" [ratedUserId]="driverId()" [person]="driverName()"
          (rated)="saved.set(true)" (cancelled)="open.set(false)" />
      } @else {
        <button type="button" class="secondary" (click)="open.set(true)">Noter le conducteur</button>
      }
    } @else if (error()) {
      <p role="alert">Impossible de vérifier si le conducteur a déjà été noté.</p>
    }
  `,
})
export class RateDriver implements OnInit {
  private readonly notes = inject(NotesService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  readonly tripId = input.required<number>();
  readonly driverId = input.required<number>();
  readonly driverName = input.required<string>();
  readonly eligible = signal(false);
  readonly open = signal(false);
  readonly saved = signal(false);
  readonly error = signal(false);

  ngOnInit(): void {
    const raterId = this.auth.user()?.id;
    if (raterId == null || raterId === this.driverId()) return;
    this.notes.listTripRatings({ tripId: this.tripId() }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: ratings => this.eligible.set(!ratings.some(
        rating => rating.raterId === raterId && rating.ratedId === this.driverId(),
      )),
      error: () => this.error.set(true),
    });
  }
}
