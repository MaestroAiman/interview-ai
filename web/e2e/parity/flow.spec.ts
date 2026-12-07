import { test } from '@playwright/test';
import { open, shot, signIn } from './helpers';

// Parcours du setup jusqu'à la session : le lancement crée une vraie session, donc ce fichier tourne
// après les écrans en lecture seule (projets « *-flow », qui en dépendent) et avec un utilisateur dédié.

test.describe('parcours', () => {
  test('setup : passerelle puis les 5 étapes, puis la session', async ({ page }, info) => {
    await signIn(page, info, 'parity-setup@example.com');
    await open(page, info, '/setup.xhtml', '/setup');
    await shot(page, 'setup-0-gateway');

    await page.locator('.type-card', { hasText: 'Configure Manually' }).click();
    await shot(page, 'setup-1-type');
    await page.locator('.type-card', { hasText: 'Technical' }).click();
    await page.locator('.btn-primary-custom:visible', { hasText: 'Next' }).click();

    await page.locator('.position-chip', { hasText: 'Software Engineer' }).click();
    await shot(page, 'setup-2-position');
    await page.locator('.btn-primary-custom:visible', { hasText: 'Next' }).click();

    await page.locator('.difficulty-option', { hasText: 'Mid-level' }).click();
    await shot(page, 'setup-3-level');
    await page.locator('.btn-primary-custom:visible', { hasText: 'Next' }).click();

    await shot(page, 'setup-4-count');
    await page.locator('.btn-primary-custom:visible', { hasText: 'Next' }).click();

    await shot(page, 'setup-5-confirm');
    await page.locator('.btn-primary-custom:visible', { hasText: 'Launch' }).click();

    await page.waitForURL(/session/);
    await page.locator('#answerInput, textarea').first().waitFor();
    await shot(page, 'session');
  });
});
