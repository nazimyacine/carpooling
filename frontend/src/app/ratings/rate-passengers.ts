import { Component, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import type { RatingCandidateResponse } from '../api/models/rating-candidate-response';
import { NotesService } from '../api/services/notes.service';
import { apiError, driverLabel } from '../core/trip-display';
import { RatingForm } from './rating-form';

@Component({
  selector: 'app-rate-passengers',
  imports: [RatingForm],
  template: `
    @if (candidates().length) {
      <button type="button" class="secondary" [attr.aria-expanded]="open()" (click)="open.set(!open())">
        Noter les passagers
      </button>
      @if (open()) {
        @if (selected(); as candidate) {
          <app-rating-form [tripId]="tripId()" [ratedUserId]="candidate.userId" [person]="personName(candidate)"
            (rated)="markRated(candidate.userId)" (cancelled)="selected.set(null)" />
        } @else {
          <ul class="candidates" aria-label="Passagers à noter">
            @for (candidate of candidates(); track candidate.userId) {
              <li><button type="button" class="secondary" (click)="selected.set(candidate)">
                Noter {{ personName(candidate) }}
              </button></li>
            }
          </ul>
        }
      }
    }
    @if (saved()) { <p role="status">Note enregistrée.</p> }
    @if (error()) { <p class="error-summary" role="alert">{{ error() }}</p> }
  `,
  styles: `
    .candidates { display: grid; gap: 6px; list-style: none; padding: 0; margin: 10px 0 0; }
  `,
})
export class RatePassengers implements OnInit {
  private readonly notes = inject(NotesService);
  private readonly destroyRef = inject(DestroyRef);

  readonly tripId = input.required<number>();
  readonly candidates = signal<RatingCandidateResponse[]>([]);
  readonly selected = signal<RatingCandidateResponse | null>(null);
  readonly open = signal(false);
  readonly saved = signal(false);
  readonly error = signal('');
  readonly personName = driverLabel;

  ngOnInit(): void {
    this.notes.listDriverRatingCandidates({ tripId: this.tripId() })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: candidates => this.candidates.set(candidates),
        error: error => this.error.set(apiError(error, 'Impossible de charger les passagers à noter.')),
      });
  }

  markRated(userId: number): void {
    this.candidates.update(candidates => candidates.filter(candidate => candidate.userId !== userId));
    this.selected.set(null);
    this.saved.set(true);
  }
}
