import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-passenger-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    <div class="workspace">
      <nav class="workspace-nav" aria-label="Espace passager">
        <a routerLink="/passenger" routerLinkActive="current"
          [routerLinkActiveOptions]="{ paths: 'exact', queryParams: 'ignored', fragment: 'ignored', matrixParams: 'ignored' }"
          ariaCurrentWhenActive="page">Rechercher</a>
        <a routerLink="/passenger/reservations" routerLinkActive="current"
          ariaCurrentWhenActive="page">Mes réservations</a>
      </nav>
      <router-outlet />
    </div>
  `
})
export class PassengerShell {}
