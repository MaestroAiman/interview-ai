import { expect, test, type Page } from '@playwright/test';

// Parcours de la phase 6 sur l'API simulée. Un rechargement de page réinitialise MSW (et la
// connexion) : on navigue donc uniquement par l'interface après la connexion.

async function signIn(page: Page, email: string) {
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill('password');
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
}

test('setup manuel, session adaptative de 5 questions puis résultats', async ({ page }) => {
  await signIn(page, 'ana@example.com');
  await expect(page.getByRole('heading', { name: 'Good day, Ana Martin' })).toBeVisible();
  await expect(page.locator('canvas[aria-label="Score trend"]')).toBeVisible();

  await page.getByRole('link', { name: /New Interview/ }).click();
  await expect(page).toHaveTitle('Setup Interview — InterviewAI');
  await page.getByRole('button', { name: /Configure Manually/ }).click();
  await page.getByRole('button', { name: /Technical/ }).click();
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByLabel('Target job position').fill('Backend Engineer');
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByRole('button', { name: /Mid-level/ }).click();
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByLabel('Number of questions').fill('5');
  await expect(page.locator('.count-value')).toHaveText('5');
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByRole('button', { name: 'Launch Interview' }).click();

  await expect(page).toHaveURL(/\/session\/s-\d+$/);
  await expect(page).toHaveTitle('Interview Session — InterviewAI');
  for (let i = 1; i <= 5; i++) {
    await expect(page.getByTestId('question-index')).toHaveText(String(i));
    await page
      .getByLabel('Your answer')
      .fill(`Answer number ${i} with enough words to score a little higher`);
    // Envoi désactivé tant que la question suivante n'est pas affichée (500 ms), puis actif.
    await expect(page.getByRole('button', { name: 'Send answer' })).toBeEnabled();
    await page.getByRole('button', { name: 'Send answer' }).click();
    await expect(page.locator('#sessionBody')).toHaveClass(/has-feedback/);
    await page.getByRole('button', { name: /Next Question/ }).click();
  }

  await expect(page).toHaveURL(/\/results\/s-\d+$/);
  await expect(page.getByTestId('overall-score')).toHaveText('6.0');
  await expect(page.getByRole('heading', { name: 'Session Summary' })).toBeVisible();
  await page.getByRole('button', { name: /Question 3/ }).click();
  await expect(page.getByText('Answer number 3 with enough words')).toBeVisible();

  await page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name: 'History' }).click();
  await expect(page.getByRole('cell', { name: 'Backend Engineer' })).toBeVisible();
});

test('administration : compteurs, tri et création d’utilisateur', async ({ page }) => {
  await signIn(page, 'admin@example.com');
  const nav = page.getByRole('navigation', { name: 'Main' });

  await nav.getByRole('link', { name: 'Admin' }).click();
  await expect(page).toHaveTitle('Admin Dashboard — InterviewAI');
  await expect(page.locator('.admin-stat-completed')).toHaveText('2');
  await page.getByRole('button', { name: 'User ID' }).click();
  await expect(page.locator('th[aria-sort="ascending"]')).toHaveCount(1);

  await nav.getByRole('link', { name: 'Users' }).click();
  await expect(page).toHaveTitle('Admin — Users — InterviewAI');
  await expect(page.getByText('2 registered users')).toBeVisible();
  await page.getByRole('button', { name: '+ Add New User' }).click();
  await page.getByLabel('Name *').fill('Chloé Durand');
  await page.getByLabel('Email *').fill('chloe@example.com');
  await page.getByLabel('Password *').fill('secret123');
  await page.getByRole('button', { name: 'Save' }).click();
  await expect(page.locator('.alert-banner-success')).toHaveText('User "Chloé Durand" created successfully.');
  await expect(page.getByText('3 registered users')).toBeVisible();

  page.once('dialog', (dialog) => void dialog.accept());
  await page
    .getByRole('row', { name: /chloe@example.com/ })
    .getByRole('button', { name: 'Delete' })
    .click();
  await expect(page.locator('.alert-banner-success')).toHaveText('User deleted successfully.');
  await expect(page.getByText('2 registered users')).toBeVisible();
});
