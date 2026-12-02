import { expect, test } from '@playwright/test';
import { accounts, login } from './support';

test.describe('Connexion', () => {
  test('un compte valide arrive sur son espace', async ({ page }) => {
    // Act
    await login(page, accounts.max, 'Passager');

    // Assert
    await expect(page).toHaveURL(/\/passenger$/);
    await expect(page.getByRole('heading', { name: 'Rechercher un trajet' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Mon profil' })).toHaveText('Max');
    await expect(page.getByRole('button', { name: 'Déconnexion' })).toBeVisible();
  });

  test('un mauvais mot de passe affiche une erreur', async ({ page }) => {
    // Act
    await login(page, accounts.max, 'Passager', 'mauvais-mot-de-passe');

    // Assert
    await expect(page.getByRole('alert')).toContainText('incorrect');
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByRole('button', { name: 'Déconnexion' })).toHaveCount(0);
  });
});
