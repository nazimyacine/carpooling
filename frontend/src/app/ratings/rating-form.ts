import { Component, DestroyRef, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { NotesService } from '../api/services/notes.service';
import { apiError } from '../core/trip-display';

@Component({
  selector: 'app-rating-form',
  imports: [ReactiveFormsModule],
  template: `
    <form class="rating-form" [formGroup]="form" (ngSubmit)="save()">
      <label>
        Note pour {{ person() }}
        <select formControlName="score">
          <option [ngValue]="null">Choisir une note</option>
          @for (score of scores; track score) {
            <option [ngValue]="score">{{ score }} / 5</option>
          }
        </select>
      </label>
      <label>
        Commentaire (facultatif)
        <textarea formControlName="comment" rows="2" maxlength="500"></textarea>
      </label>
      @if (error()) { <p class="error-summary" role="alert">{{ error() }}</p> }
      <div class="workspace-actions">
        <button type="submit" class="secondary" [disabled]="form.invalid || saving()">
          {{ saving() ? 'Enregistrement…' : 'Enregistrer la note' }}
        </button>
        <button type="button" class="secondary" [disabled]="saving()" (click)="cancelled.emit()">Fermer</button>
      </div>
    </form>
  `,
  styles: `
    .rating-form { margin-top: 12px; text-align: left; }
    label { margin: 0 0 10px; }
    select, textarea { display: block; width: 100%; margin-top: 5px; padding: 8px; border: 1px solid #c8d5ce; border-radius: 8px; background: white; font: inherit; }
    textarea { resize: vertical; }
  `,
})
export class RatingForm {
  private readonly notes = inject(NotesService);
  private readonly destroyRef = inject(DestroyRef);

  readonly tripId = input.required<number>();
  readonly ratedUserId = input.required<number>();
  readonly person = input.required<string>();
  readonly rated = output<void>();
  readonly cancelled = output<void>();
  readonly scores = [1, 2, 3, 4, 5];
  readonly saving = signal(false);
  readonly error = signal('');
  readonly form = new FormGroup({
    score: new FormControl<number | null>(null, [Validators.required, Validators.min(1), Validators.max(5)]),
    comment: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(500)] }),
  });

  save(): void {
    const { score, comment } = this.form.getRawValue();
    if (this.form.invalid || score === null || this.saving()) return;
    this.saving.set(true);
    this.error.set('');

    this.notes.rateTripMember({
      tripId: this.tripId(),
      body: { score, ratedUserId: this.ratedUserId(), comment: comment.trim() || undefined },
    }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.saving.set(false)),
    ).subscribe({
      next: () => this.rated.emit(),
      error: error => this.error.set(apiError(error, 'Impossible d’enregistrer la note.')),
    });
  }
}
