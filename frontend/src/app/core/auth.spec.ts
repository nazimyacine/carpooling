import { provideApiConfiguration } from '../api/api-configuration';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { Observable } from 'rxjs';
import { AuthService } from './auth.service';
import type { AuthResponse } from '../api/models';
import { VillesService } from '../api/services/villes.service';
import { AdministrationService } from '../api/services/administration.service';
import { authInterceptor } from './auth.interceptor';
import { authGuard, adminGuard } from './auth.guards';

const session = {
  token: 'test-jwt', expiresAt: new Date(Date.now() + 3600000).toISOString(),
  user: { id: 1, email: 'lea@test.fr', firstName: 'Léa', lastName: 'M', role: 'USER' }
} satisfies AuthResponse;

describe('Authentication infrastructure', () => {
  let auth: AuthService;
  let http: HttpClient;
  let requests: HttpTestingController;
  beforeEach(() => {
    sessionStorage.clear(); localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideApiConfiguration(''), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpClient); requests = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { requests.verify(); sessionStorage.clear(); localStorage.clear(); });
  function signedIn(): void {
    auth = TestBed.inject(AuthService);
    auth.login(session.user.email, 'password123').subscribe();
    const request = requests.expectOne('/api/auth/login');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush(session);
  }
  it('stores the returned session and sends its JWT only to the API', () => {
    // Arrange
    signedIn();
    // Assert
    expect(auth.user()?.firstName).toBe('Léa');
    expect(JSON.parse(sessionStorage.getItem('poolup.session')!).token).toBe('test-jwt');
    // Act
    TestBed.inject(VillesService).listCities().subscribe();
    // Assert
    const cities = requests.expectOne('/api/cities');
    expect(cities.request.headers.get('Authorization')).toBe('Bearer test-jwt');
    cities.flush([]);
    // Act & Assert
    for (const url of ['https://external.example/api/cities', '/assets/data.json']) {
      http.get(url).subscribe();
      const request = requests.expectOne(url);
      expect(request.request.headers.get('Authorization')).toBe(null);
      request.flush({});
    }
  });
  it('restores the token but checks the user on the server instead of trusting cached role', () => {
    // Arrange
    sessionStorage.setItem('poolup.session', JSON.stringify({ ...session, user: { ...session.user, role: 'ADMIN' } }));
    auth = TestBed.inject(AuthService);
    // Assert
    expect(auth.user()).toBeNull();
    // Act & Assert
    auth.verify().subscribe(user => expect(user?.role).toBe('USER'));
    requests.expectOne('/api/auth/me').flush(session.user);
  });
  it('rejects an expired stored session', () => {
    // Arrange
    sessionStorage.setItem('poolup.session', JSON.stringify({ ...session, expiresAt: '2020-01-01' }));
    // Act
    auth = TestBed.inject(AuthService);
    // Assert
    expect(auth.token()).toBeNull();
    expect(sessionStorage.getItem('poolup.session')).toBeNull();
  });
  it('ignores malformed browser data', () => {
    // Arrange
    sessionStorage.setItem('poolup.session', '{');
    // Act & Assert
    expect(TestBed.inject(AuthService).token()).toBeNull();
  });
  it('clears the session and redirects after an API 401', () => {
    // Arrange
    signedIn();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    // Act
    TestBed.inject(VillesService).listCities().subscribe({ error: () => {} });
    requests.expectOne('/api/cities').flush({}, { status: 401, statusText: 'Unauthorized' });
    // Assert
    expect(auth.user()).toBeNull(); expect(auth.token()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { expired: '1' } });
  });
  it('preserves a session when a resource returns 403', () => {
    // Arrange
    signedIn();
    // Act
    TestBed.inject(AdministrationService).listUsers().subscribe({ error: () => {} });
    requests.expectOne('/api/admin/users').flush({}, { status: 403, statusText: 'Forbidden' });
    // Assert
    expect(auth.token()).toBe('test-jwt');
  });
  it('redirects a visitor to login with the requested route', () => {
    // Act
    const result = TestBed.runInInjectionContext(() => authGuard({} as ActivatedRouteSnapshot, { url: '/driver' } as RouterStateSnapshot)) as Observable<UrlTree>;
    // Assert
    result.subscribe(tree => expect(TestBed.inject(Router).serializeUrl(tree)).toBe('/login?returnUrl=%2Fdriver'));
  });
  it('allows a connected user after server validation', () => {
    // Arrange
    signedIn();
    // Act
    const result = TestBed.runInInjectionContext(() => authGuard({} as ActivatedRouteSnapshot, { url: '/passenger' } as RouterStateSnapshot)) as Observable<boolean>;
    // Act & Assert
    result.subscribe(value => expect(value).toBe(true));
    requests.expectOne('/api/auth/me').flush(session.user);
  });
  it.each(['USER', 'ADMIN'] as const)('checks the admin route against the server role %s', role => {
    // Arrange
    signedIn();
    // Act
    const result = TestBed.runInInjectionContext(() => adminGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot)) as Observable<boolean | UrlTree>;
    // Act & Assert
    result.subscribe(value => {
      if (role === 'ADMIN') expect(value).toBe(true);
      else expect(TestBed.inject(Router).serializeUrl(value as UrlTree)).toBe('/passenger');
    });
    requests.expectOne('/api/auth/me').flush({ ...session.user, role });
  });
});
