import { provideApiConfiguration } from './api/api-configuration';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth.service';

describe('Application shell', () => {
  beforeEach(() => {
    sessionStorage.clear(); localStorage.clear();
    TestBed.configureTestingModule({ imports: [App], providers: [provideApiConfiguration(''), provideHttpClient(), provideRouter([])] });
  });
  it('shows the brand without account controls when signed out', () => {
    // Arrange
    const fixture = TestBed.createComponent(App);
    // Act
    fixture.detectChanges();
    // Assert
    expect(fixture.nativeElement.textContent).toContain('PoolUp');
    expect(fixture.nativeElement.textContent).not.toContain('Déconnexion');
  });
  it('changes mode from the header and clears the account on logout', () => {
    // Arrange
    const fixture = TestBed.createComponent(App);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const auth = TestBed.inject(AuthService);
    auth.user.set({ id: 1, email: 'lea@test.fr', firstName: 'Léa', lastName: 'M', role: 'USER' });
    fixture.detectChanges();
    // Act
    fixture.componentInstance.switchMode('driver');
    // Assert
    expect(localStorage.getItem('poolup.mode')).toBe('driver');
    // Act
    fixture.componentInstance.logout();
    // Assert
    expect(auth.user()).toBeNull();
  });
});
