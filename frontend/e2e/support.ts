import { expect, type APIRequestContext, type Page } from '@playwright/test';

/** Every demo account shares this password (see the README and docs/demo.md). */
export const DEMO_PASSWORD = 'demo1234';

export const accounts = {
  nazim: 'nazim@demo.poolup.fr',
  hela: 'hela@demo.poolup.fr',
  max: 'max@demo.poolup.fr'
} as const;

export type Mode = 'Passager' | 'Conducteur';

/** Signs in through the login screen and waits for the account's space. */
export async function login(page: Page, email: string, mode: Mode = 'Passager', password = DEMO_PASSWORD): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Adresse e-mail').fill(email);
  await page.getByLabel('Mot de passe').fill(password);
  await page.getByRole('radio', { name: new RegExp(mode) }).check();
  await page.getByRole('button', { name: /^Se connecter comme/ }).click();
}

/** Tomorrow's date in Paris, as the search form expects it (AAAA-MM-JJ). */
export function tomorrowInParis(): string {
  const tomorrow = new Date(Date.now() + 24 * 3600 * 1000);
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Paris' }).format(tomorrow);
}

/** Bearer token of a demo account, obtained from the API (test setup only). */
export async function apiToken(request: APIRequestContext, email: string): Promise<string> {
  const response = await request.post('/api/auth/login', { data: { email, password: DEMO_PASSWORD } });
  expect(response.ok()).toBeTruthy();
  return (await response.json()).token as string;
}
