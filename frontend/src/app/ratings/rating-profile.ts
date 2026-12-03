import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import type { UserRatingSummary } from '../api/models/user-rating-summary';
import { NotesService } from '../api/services/notes.service';
import { AuthService } from '../core/auth.service';

@Component({
  template: `
    <div class="workspace">
      <h1>Mon profil</h1>
      @if (user(); as account) {
        <section class="workspace-card">
          <h2>{{ account.firstName }} {{ account.lastName }}</h2>
          <p>{{ account.email }}</p>
          @if (account.carModel) { <p>{{ account.carModel }}</p> }
          @if (rating(); as summary) {
            @if (summary.totalRatings) {
              <p>Note moyenne · {{ summary.averageScore }} / 5 ({{ summary.totalRatings }} avis)</p>
            } @else {
              <p>Aucune note reçue (0 avis).</p>
            }
          } @else if (unavailable()) {
            <p role="alert">Note moyenne indisponible.</p>
          } @else {
            <p role="status">Chargement de la note moyenne…</p>
          }
        </section>
      }
    </div>
    <div class="live-test" style="margin-top: 2rem; font-size: .75rem; opacity: .6;">
      Test
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testSimple()">simple</button>
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testPathVariable()">path variable</button>
      <button type="button" style="width: auto; padding: 2px 8px; font-size: .75rem;" (click)="testBody()">body</button>
    </div>
  `,
})
export class RatingProfile {
  readonly user = inject(AuthService).user;
  readonly rating = signal<UserRatingSummary | null>(null);
  readonly unavailable = signal(false);

  constructor() {
    const notes = inject(NotesService);
    const userId = this.user()?.id;
    if (userId == null) {
      this.unavailable.set(true);
      return;
    }
    notes.getUserRatingSummary({ userId }).pipe(takeUntilDestroyed()).subscribe({
      next: summary => this.rating.set(summary),
      error: () => this.unavailable.set(true),
    });
  }

  // ===== LIVE CODING : modèles à copier =====

  // Sans paramètre : GET qui renvoie un texte
  testSimple(): void {
    fetch('/api/live/ratings/test')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @PathVariable : la valeur est dans l'URL
  testPathVariable(): void {
    fetch('/api/live/ratings/echo/42')
      .then(response => response.text())
      .then(text => alert(text));
  }

  // @RequestBody : POST avec un corps JSON
  testBody(): void {
    fetch('/api/live/ratings/body', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ texte: 'hello' })
    })
      .then(response => response.text())
      .then(text => alert(text));
  }
}
