import { Component, ViewEncapsulation } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-admin-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  // Shared by the three admin screens displayed in the outlet.
  encapsulation: ViewEncapsulation.None,
  styles: `
    .admin-filter { min-width: 180px; }
    .admin-search { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: end; gap: 14px; margin-bottom: 20px; }
    .admin-search .primary { width: auto; padding: 13px 22px; }
    .admin-quote { margin: .6rem 0 0; padding: .6rem .9rem; border-left: 3px solid #ce9640; background: #fbf7ef; white-space: pre-wrap; }
    @media (max-width: 460px) { .admin-search { grid-template-columns: 1fr; } }
  `,
  template: `
    <div class="workspace">
      <nav class="workspace-nav" aria-label="Administration">
        <a routerLink="/admin/signalements" routerLinkActive="current" ariaCurrentWhenActive="page">Signalements</a>
        <a routerLink="/admin/utilisateurs" routerLinkActive="current" ariaCurrentWhenActive="page">Utilisateurs</a>
        <a routerLink="/admin/trajets" routerLinkActive="current" ariaCurrentWhenActive="page">Trajets</a>
      </nav>
      <router-outlet />
    </div>
  `
})
export class AdminShell {}
