import { expect, test, type APIRequestContext } from '@playwright/test';
import { accounts, apiToken, login, tomorrowInParis } from './support';

/**
 * Cancels Max's confirmed booking on Nazim's trip La Défense -> Lille, if any, so that the scenario
 * can be replayed without reloading the demo data (it restores the seat count of the demo).
 */
async function cancelMaxBookingOnNazimTrip(request: APIRequestContext): Promise<void> {
  const token = await apiToken(request, accounts.max);
  const headers = { Authorization: `Bearer ${token}` };
  const bookings = await (await request.get('/api/bookings/mine', { headers })).json();
  for (const booking of bookings) {
    const trip = booking.trip;
    if (booking.status === 'CONFIRMED' && trip?.driver?.firstName === 'Nazim'
      && trip?.departureCity?.name === 'La Défense' && trip?.arrivalCity?.name === 'Lille') {
      expect((await request.post(`/api/bookings/${booking.id}/cancel`, { headers })).ok()).toBeTruthy();
    }
  }
}

test.describe('Recherche et réservation', () => {
  test.beforeEach(async ({ request }) => cancelMaxBookingOnNazimTrip(request));
  test.afterEach(async ({ request }) => cancelMaxBookingOnNazimTrip(request));

  test('un passager trouve le trajet de Nazim sur la carte, réserve une place et la retrouve', async ({ page }) => {
    // Arrange
    await login(page, accounts.max, 'Passager');
    await expect(page).toHaveURL(/\/passenger$/);

    // Act: search La Défense -> Lille tomorrow
    await page.getByLabel('Ville de départ').selectOption({ label: 'La Défense' });
    await page.getByLabel('Ville d’arrivée').selectOption({ label: 'Lille' });
    await page.getByLabel('Date de départ').fill(tomorrowInParis());
    await page.getByRole('button', { name: 'Rechercher' }).click();

    // Assert: results and map
    await expect(page.getByRole('heading', { name: /trajets? trouvés?/ })).toBeVisible();
    const results = page.getByRole('listitem').filter({ hasText: 'La Défense → Lille' });
    const nazimTrip = results.filter({ hasText: 'Nazim' });
    await expect(nazimTrip).toHaveCount(1);
    await expect(results.filter({ hasText: 'Sofia' })).toHaveCount(1);
    const map = page.getByRole('region', { name: 'Carte des villes de départ et d’arrivée' });
    await expect(map).toBeVisible();
    await expect(map.locator('path.leaflet-interactive').first()).toBeVisible();

    // Act: open Nazim's trip and book one seat
    await nazimTrip.getByRole('link', { name: 'La Défense → Lille' }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'La Défense → Lille' })).toBeVisible();
    await expect(page.getByText('Places restantes · 2 sur 3')).toBeVisible();
    await page.getByLabel('Nombre de places').fill('1');
    await page.getByRole('button', { name: 'Réserver' }).click();

    // Assert: confirmed, then listed in "Mes réservations"
    await expect(page.getByRole('status')).toHaveText('Votre réservation est confirmée.');
    await page.getByRole('link', { name: 'Voir mes réservations' }).click();
    await expect(page.getByRole('heading', { level: 1, name: 'Mes réservations' })).toBeVisible();
    const upcoming = page.locator('section').filter({ has: page.getByRole('heading', { name: 'À venir' }) });
    const booking = upcoming.getByRole('listitem').filter({ hasText: 'La Défense → Lille' }).filter({ hasText: 'Nazim' });
    await expect(booking).toHaveCount(1);
    await expect(booking).toContainText('Confirmée');
    await expect(booking).toContainText('1 place(s)');
  });
});
