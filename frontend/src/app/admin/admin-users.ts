import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import type { AdminUserResponse } from '../api/models';
import { AdministrationService } from '../api/services/administration.service';
import { apiError } from '../core/trip-display';
import { dateLabel } from './admin-display';

type Sanction = 'suspend' | 'reactivate';

@Component({
  selector: 'app-admin-users',
  imports: [FormsModule],
  templateUrl: './admin-users.html'
})
export class AdminUsers {
  private readonly api = inject(AdministrationService);
  private readonly destroyRef = inject(DestroyRef);
  readonly users = signal<AdminUserResponse[]>([]);
  readonly query = signal('');
  readonly loading = signal(true);
  readonly error = signal('');
  readonly feedback = signal('');
  readonly busy = signal(false);
  /** Account and action waiting for confirmation. */
  readonly confirming = signal<{ id: number; action: Sanction } | null>(null);
  readonly dateLabel = dateLabel;

  constructor() {
    this.search();
  }

  search(): void {
    const query = this.query().trim();
    this.loading.set(true);
    this.error.set('');
    this.confirming.set(null);
    this.api.listUsers(query ? { query } : {}).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: users => this.users.set(users),
      error: error => this.error.set(apiError(error, 'Impossible de charger les utilisateurs.'))
    });
  }

  fullName(user: AdminUserResponse): string {
    return [user.firstName, user.lastName].filter(Boolean).join(' ') || 'Sans nom';
  }

  isConfirming(user: AdminUserResponse, action: Sanction): boolean {
    const pending = this.confirming();
    return pending !== null && pending.id === user.id && pending.action === action;
  }

  ask(user: AdminUserResponse, action: Sanction): void {
    if (user.id == null) return;
    this.feedback.set('');
    this.confirming.set({ id: user.id, action });
  }

  confirm(user: AdminUserResponse): void {
    const pending = this.confirming();
    if (user.id == null || pending?.id !== user.id || this.busy()) return;
    const id = user.id;
    const request = pending.action === 'suspend' ? this.api.suspendUser({ id }) : this.api.reactivateUser({ id });
    this.busy.set(true);
    this.error.set('');
    request.pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false))
    ).subscribe({
      next: updated => {
        this.users.update(users => users.map(item => item.id === id ? updated : item));
        this.confirming.set(null);
        this.feedback.set(pending.action === 'suspend'
          ? `Le compte de ${this.fullName(updated)} est suspendu : il ne peut plus se connecter.`
          : `Le compte de ${this.fullName(updated)} est réactivé.`);
      },
      error: error => {
        this.confirming.set(null);
        this.error.set(apiError(error, pending.action === 'suspend'
          ? 'Impossible de suspendre ce compte.'
          : 'Impossible de réactiver ce compte.'));
      }
    });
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
