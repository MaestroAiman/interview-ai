import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

// Accessibilité (MIGRATION_PLAN.md §10, phase 8) : axe-core sur chaque écran, API simulée par MSW.
// Un rechargement réinitialise MSW : après la connexion, on navigue uniquement par l'interface.
//
// Exigence du plan : zéro violation critique. On exige ici zéro violation « critical » ou « serious »,
// à une exception connue : `color-contrast`. Les couleurs du design system (P4) donnent des rapports
// de 2,3 à 4,1 pour le texte atténué (#475569, #6c757d), 3,7 pour le texte blanc des boutons
// (#3b82f6) et 3,9 pour les liens (#0d6efd), contre 4,5 exigé par WCAG AA. Les corriger change le
// rendu : décision D-031, à prendre après les captures comparées. Définir A11Y_CONTRAST=1 pour que
// le test échoue aussi sur le contraste (vérifier une correction).

const EXPECTED_VIOLATION_RULES = new Set(process.env.A11Y_CONTRAST ? [] : ['color-contrast']);

async function expectNoSeriousViolations(page: Page, label: string) {
  const { violations } = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'])
    .analyze();
  const blocking = violations.filter(
    (v) => (v.impact === 'critical' || v.impact === 'serious') && !EXPECTED_VIOLATION_RULES.has(v.id),
  );
  const report = blocking.map(
    (v) => `${v.id} (${v.impact}) : ${v.nodes.length} élément(s), ex. ${v.nodes[0]?.target.join(' ')}`,
  );
  expect(report, `Violations axe sur ${label}`).toEqual([]);
}

async function signIn(page: Page, email: string) {
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill('password');
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
}

test('pages publiques : login et register', async ({ page }) => {
  await page.goto('/login');
  await expect(page.getByRole('button', { name: 'Sign In' })).toBeVisible();
  await expectNoSeriousViolations(page, 'login');
  await page.getByRole('link', { name: /Create one/ }).click();
  await expect(page.getByRole('button', { name: 'Create my account' })).toBeVisible();
  await expectNoSeriousViolations(page, 'register');
});

test('parcours utilisateur : dashboard, setup, session, résultats, historique, progression, profil', async ({
  page,
}) => {
  // Une quinzaine d'analyses axe sur un même parcours : plus long que le délai par défaut.
  test.setTimeout(90_000);
  await signIn(page, 'ana@example.com');
  const nav = page.getByRole('navigation', { name: 'Main' });
  await expect(page.locator('canvas[aria-label="Score trend"]')).toBeVisible();
  await expectNoSeriousViolations(page, 'dashboard');

  await nav.getByRole('link', { name: 'Practice' }).click();
  await expect(page.getByRole('button', { name: /Configure Manually/ })).toBeVisible();
  await expectNoSeriousViolations(page, 'setup (passerelle)');
  await page.getByRole('button', { name: /Configure Manually/ }).click();
  await expectNoSeriousViolations(page, 'setup (étape 1)');
  await page.getByRole('button', { name: /Technical/ }).click();
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByLabel('Target job position').fill('Backend Engineer');
  await expectNoSeriousViolations(page, 'setup (étape 2)');
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByRole('button', { name: /Mid-level/ }).click();
  await expectNoSeriousViolations(page, 'setup (étape 3)');
  await page.getByRole('button', { name: 'Next →' }).click();
  await expectNoSeriousViolations(page, 'setup (étape 4)');
  await page.getByRole('button', { name: 'Next →' }).click();
  await expectNoSeriousViolations(page, 'setup (étape 5)');
  await page.getByRole('button', { name: 'Launch Interview' }).click();

  await expect(page).toHaveURL(/\/session\/s-\d+$/);
  await expect(page.getByLabel('Your answer')).toBeVisible();
  await expectNoSeriousViolations(page, 'session');
  await page.getByLabel('Your answer').fill('A reasonably long answer so that the score is not zero at all');
  await expect(page.getByRole('button', { name: 'Send answer' })).toBeEnabled();
  await page.getByRole('button', { name: 'Send answer' }).click();
  await expect(page.locator('#sessionBody')).toHaveClass(/has-feedback/);
  await expectNoSeriousViolations(page, 'session (feedback)');
  await page.getByRole('button', { name: /Next Question/ }).click();

  // Résultats d'une session terminée : depuis l'historique.
  await page.getByRole('link', { name: /Quit/ }).click();
  await nav.getByRole('link', { name: 'History' }).click();
  await expect(page.getByRole('heading', { name: /History/ })).toBeVisible();
  await expectNoSeriousViolations(page, 'history');
  await page.getByRole('link', { name: 'Review' }).first().click();
  await expect(page).toHaveURL(/\/results\//);
  await expect(page.getByTestId('overall-score')).toBeVisible();
  await page.getByRole('button', { name: /Question 1/ }).click();
  await expectNoSeriousViolations(page, 'results');

  await nav.getByRole('link', { name: 'Progress' }).click();
  await expect(page.locator('canvas').first()).toBeVisible();
  await expectNoSeriousViolations(page, 'progress');
  await nav.getByRole('link', { name: 'Profile' }).click();
  await expect(page.getByRole('button', { name: 'Save Changes' })).toBeVisible();
  await expectNoSeriousViolations(page, 'profile');
});

test('administration : dashboard et utilisateurs (formulaire ouvert)', async ({ page }) => {
  await signIn(page, 'admin@example.com');
  const nav = page.getByRole('navigation', { name: 'Main' });
  await nav.getByRole('link', { name: 'Admin' }).click();
  await expect(page.locator('.admin-stat-completed')).toBeVisible();
  await expectNoSeriousViolations(page, 'admin dashboard');
  await nav.getByRole('link', { name: 'Users' }).click();
  await expect(page.getByText(/registered users/)).toBeVisible();
  await expectNoSeriousViolations(page, 'admin users');
  await page.getByRole('button', { name: '+ Add New User' }).click();
  await expectNoSeriousViolations(page, 'admin users (formulaire)');
});
