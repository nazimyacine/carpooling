import { Injectable, inject, signal } from '@angular/core';
import { Observable, of, tap } from 'rxjs';
import type { AuthResponse, RegisterRequest, UserResponse } from '../api/models';
import { AuthentificationService } from '../api/services/authentification.service';

export type TravelMode = 'passenger' | 'driver';
type Session = Required<AuthResponse>;

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(AuthentificationService);
  private readonly sessionKey = 'poolup.session';
  readonly user = signal<UserResponse | null>(null);
  readonly mode = signal<TravelMode>(localStorage.getItem('poolup.mode') === 'driver' ? 'driver' : 'passenger');
  private session: Session | null = this.restore();

  private restore(): Session | null {
    try {
      const saved: AuthResponse | null = JSON.parse(sessionStorage.getItem(this.sessionKey) ?? 'null');
      if (saved && this.isSession(saved)) {
        return saved;
      }
    } catch { /* Invalid browser data is treated as a signed-out session. */ }
    sessionStorage.removeItem(this.sessionKey);
    return null;
  }

  token(): string | null {
    if (this.session && Date.parse(this.session.expiresAt) <= Date.now()) this.clear();
    return this.session?.token ?? null;
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.api.login({ body: { email, password } }).pipe(tap(response => this.save(response)));
  }

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.api.register({ body: request }).pipe(tap(response => this.save(response)));
  }

  private save(response: AuthResponse): void {
    if (!this.isSession(response)) throw new Error('Réponse de connexion invalide.');
    this.session = response;
    sessionStorage.setItem(this.sessionKey, JSON.stringify(response));
    this.user.set(response.user);
  }

  private isSession(response: AuthResponse): response is Session {
    return typeof response.token === 'string' && response.token.length > 0
      && typeof response.expiresAt === 'string' && Date.parse(response.expiresAt) > Date.now()
      && !!response.user;
  }

  // Revalidate the account on protected navigation, including after a reload or suspension.
  verify(): Observable<UserResponse | null> {
    if (!this.token()) return of(null);
    return this.api.getCurrentUser().pipe(tap(user => this.user.set(user)));
  }

  setMode(mode: TravelMode): void {
    this.mode.set(mode);
    localStorage.setItem('poolup.mode', mode);
  }

  clear(): void {
    this.session = null;
    this.user.set(null);
    sessionStorage.removeItem(this.sessionKey);
  }

  home(): string {
    return this.user()?.role === 'ADMIN' ? '/admin' : this.mode() === 'driver' ? '/driver' : '/passenger';
  }
}
