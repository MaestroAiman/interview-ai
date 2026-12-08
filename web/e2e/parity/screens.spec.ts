import { test } from '@playwright/test';
import { open, sessionIds, shot, signIn } from './helpers';

// Écrans en lecture seule : aucune donnée n'est modifiée (le parcours qui crée une session est dans flow.spec.ts).

test.describe('écrans publics', () => {
  test('login', async ({ page }, info) => {
    await open(page, info, '/login.xhtml', '/login');
    await shot(page, 'login', false);
  });
  test('register', async ({ page }, info) => {
    await open(page, info, '/register.xhtml', '/register');
    await shot(page, 'register', false);
  });
  test('error', async ({ page }, info) => {
    await open(page, info, '/error.xhtml', '/page-inexistante');
    await shot(page, 'error', false);
  });
});

test.describe('utilisateur', () => {
  test.beforeEach(async ({ page }, info) => signIn(page, info, 'parity-user@example.com'));

  test('dashboard', async ({ page }) => {
    await shot(page, 'dashboard');
  });
  test('history', async ({ page }, info) => {
    await open(page, info, '/history.xhtml', '/history');
    await shot(page, 'history');
  });
  test('progress', async ({ page }, info) => {
    await open(page, info, '/progress.xhtml', '/progress');
    await shot(page, 'progress');
  });
  test('profile', async ({ page }, info) => {
    await open(page, info, '/profile.xhtml', '/profile');
    await shot(page, 'profile');
  });
  test('results', async ({ page }, info) => {
    const { completed } = await sessionIds();
    await open(page, info, `/results.xhtml?sessionId=${completed}`, `/results/${completed}`);
    await shot(page, 'results');
  });
  test('results (détail ouvert)', async ({ page }, info) => {
    const { completed } = await sessionIds();
    await open(page, info, `/results.xhtml?sessionId=${completed}`, `/results/${completed}`);
    await page
      .locator('.breakdown-row, .answer-row, [class*="breakdown"] > *')
      .filter({ hasText: /Question 1/ })
      .first()
      .click();
    await shot(page, 'results-expanded');
  });
});

test.describe('administrateur', () => {
  test.beforeEach(async ({ page }, info) => signIn(page, info, 'parity-admin@example.com'));

  test('admin dashboard', async ({ page }, info) => {
    await open(page, info, '/admin/dashboard.xhtml', '/admin/dashboard');
    await shot(page, 'admin-dashboard');
  });
  test('admin users', async ({ page }, info) => {
    await open(page, info, '/admin/users.xhtml', '/admin/users');
    await shot(page, 'admin-users');
  });
  test('admin users : formulaire de création', async ({ page }, info) => {
    await open(page, info, '/admin/users.xhtml', '/admin/users');
    await page.getByRole('button', { name: /Add New User/ }).click();
    await shot(page, 'admin-users-form');
  });
});
