import { expect, test, type Browser, type Page } from '@playwright/test';
import { accounts, login, type Mode } from './support';

/** Opens the discussion La Défense -> Lille in a separate browser context and waits for the live connection. */
async function openDiscussion(browser: Browser, email: string, mode: Mode): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await login(page, email, mode);
  await page.getByRole('link', { name: 'Messages' }).click();
  await page.getByRole('navigation', { name: 'Discussions de mes trajets' })
    .getByRole('link', { name: /La Défense → Lille/ }).click();
  await expect(page.getByRole('heading', { name: 'La Défense → Lille' })).toBeVisible();
  await expect(page.getByText('Connexion à la discussion…')).toBeHidden();
  await expect(page.getByRole('log', { name: 'Historique de la discussion' })).toBeVisible();
  return page;
}

test.describe('Discussion en direct', () => {
  test('un message envoyé par Hela apparaît chez Nazim sans recharger la page', async ({ browser }) => {
    // Arrange
    const nazim = await openDiscussion(browser, accounts.nazim, 'Conducteur');
    const hela = await openDiscussion(browser, accounts.hela, 'Passager');
    const text = `J'arrive dans 5 minutes (${Date.now()})`;
    const nazimUrl = nazim.url();

    // Act
    await hela.getByLabel('Votre message').fill(text);
    await hela.getByRole('button', { name: 'Envoyer' }).click();

    // Assert
    await expect(nazim.getByRole('log', { name: 'Historique de la discussion' }).getByText(text)).toBeVisible();
    await expect(hela.getByRole('log', { name: 'Historique de la discussion' }).getByText(text)).toBeVisible();
    expect(nazim.url()).toBe(nazimUrl);

    await nazim.context().close();
    await hela.context().close();
  });
});
