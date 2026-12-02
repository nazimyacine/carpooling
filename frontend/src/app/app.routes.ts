import { Routes } from '@angular/router';
import { authGuard, adminGuard } from './core/auth.guards';

export const routes: Routes = [
  { path: 'login', loadComponent: () => import('./auth/auth-page').then(m => m.AuthPage) },
  { path: 'register', loadComponent: () => import('./auth/auth-page').then(m => m.AuthPage), data: { register: true } },
  { path: 'profil', canActivate: [authGuard], loadComponent: () => import('./ratings/rating-profile').then(m => m.RatingProfile) },
  {
    path: 'messages',
    canActivate: [authGuard],
    loadComponent: () => import('./chat/chat-inbox').then(m => m.ChatInbox),
    children: [
      { path: ':tripId', loadComponent: () => import('./chat/chat-thread').then(m => m.ChatThread) },
    ],
  },
  {
    path: 'passenger',
    canActivate: [authGuard],
    loadComponent: () => import('./passenger/passenger-shell').then(m => m.PassengerShell),
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./passenger/trip-search').then(m => m.TripSearch) },
      { path: 'trajets/:id', loadComponent: () => import('./passenger/trip-detail').then(m => m.TripDetail) },
      { path: 'reservations', loadComponent: () => import('./passenger/my-bookings').then(m => m.MyBookings) }
    ]
  },
  {
    path: 'driver',
    canActivate: [authGuard],
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./driver/driver-dashboard').then(m => m.DriverDashboard) },
      { path: 'publier', loadComponent: () => import('./driver/driver-trip-form').then(m => m.DriverTripForm) },
      { path: 'trajets/:id/modifier', loadComponent: () => import('./driver/driver-trip-form').then(m => m.DriverTripForm) }
    ]
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./admin/admin-shell').then(m => m.AdminShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'signalements' },
      { path: 'signalements', loadComponent: () => import('./admin/admin-reports').then(m => m.AdminReports) },
      { path: 'utilisateurs', loadComponent: () => import('./admin/admin-users').then(m => m.AdminUsers) },
      { path: 'trajets', loadComponent: () => import('./admin/admin-trips').then(m => m.AdminTrips) }
    ]
  },
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' }
];
