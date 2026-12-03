import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import type { AdminReportResponse } from '../api/models';
import { AdministrationService } from '../api/services/administration.service';
import { apiError } from '../core/trip-display';
import { dateLabel, personLabel } from './admin-display';

type StatusFilter = 'OPEN' | 'RESOLVED' | 'ALL';

@Component({
  selector: 'app-admin-reports',
  imports: [FormsModule],
  templateUrl: './admin-reports.html'
})
export class AdminReports {
  private readonly api = inject(AdministrationService);
  private readonly destroyRef = inject(DestroyRef);
  readonly reports = signal<AdminReportResponse[]>([]);
  readonly status = signal<StatusFilter>('OPEN');
  readonly loading = signal(true);
  readonly error = signal('');
  readonly feedback = signal('');
  readonly busy = signal(false);
  /** Report whose message deletion is waiting for confirmation. */
  readonly confirmingDelete = signal<number | null>(null);
  readonly dateLabel = dateLabel;
  readonly personLabel = personLabel;

  constructor() {
    this.load();
  }

  changeStatus(status: StatusFilter): void {
    this.status.set(status);
    this.feedback.set('');
    this.load();
  }

  load(): void {
    const status = this.status();
    this.loading.set(true);
    this.error.set('');
    this.api.listReports(status === 'ALL' ? {} : { status }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: reports => this.reports.set(reports),
      error: error => this.error.set(apiError(error, 'Impossible de charger les signalements.'))
    });
  }

  targetTypeLabel(report: AdminReportResponse): string {
    switch (report.targetType) {
      case 'MESSAGE': return 'Message';
      case 'TRIP': return 'Trajet';
      case 'USER': return 'Utilisateur';
      default: return 'Cible inconnue';
    }
  }

  canDeleteMessage(report: AdminReportResponse): boolean {
    return report.targetType === 'MESSAGE' && report.target?.exists === true && report.targetId != null;
  }

  resolve(report: AdminReportResponse): void {
    if (report.id == null || this.busy()) return;
    const id = report.id;
    this.busy.set(true);
    this.error.set('');
    this.feedback.set('');
    this.api.resolveReport({ id }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false))
    ).subscribe({
      next: updated => {
        // The open list no longer shows a resolved report; the other filters keep it, updated.
        this.reports.update(reports => this.status() === 'OPEN'
          ? reports.filter(item => item.id !== id)
          : reports.map(item => item.id === id ? updated : item));
        this.feedback.set('Le signalement est résolu.');
      },
      error: error => this.error.set(apiError(error, 'Impossible de résoudre ce signalement.'))
    });
  }

  deleteMessage(report: AdminReportResponse): void {
    if (!this.canDeleteMessage(report) || this.confirmingDelete() !== report.id || this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.feedback.set('');
    this.api.deleteMessage({ id: report.targetId! }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.busy.set(false))
    ).subscribe({
      next: () => {
        this.confirmingDelete.set(null);
        this.feedback.set('Le message a été supprimé. Pensez à résoudre le signalement.');
        this.load();
      },
      error: error => {
        this.confirmingDelete.set(null);
        this.error.set(apiError(error, 'Impossible de supprimer ce message.'));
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
