import { defineConfig, devices } from '@playwright/test';

/**
 * End-to-end tests, run against the Docker stack with the demo data:
 *   docker compose down -v && docker compose up -d --build   (from the repository root)
 *   npm run e2e                                              (from frontend/)
 * They are not part of `npm test`.
 */
export default defineConfig({
  testDir: './e2e',
  outputDir: './e2e-results',
  // The scenarios share the demo accounts: one at a time.
  fullyParallel: false,
  workers: 1,
  retries: 0,
  forbidOnly: !!process.env['CI'],
  timeout: 60_000,
  expect: { timeout: 10_000 },
  reporter: [['list'], ['html', { outputFolder: 'e2e-report', open: 'never' }]],
  use: {
    baseURL: process.env['E2E_BASE_URL'] ?? 'http://localhost:8000',
    locale: 'fr-FR',
    timezoneId: 'Europe/Paris',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure'
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }]
});
