import { expect, test } from '@playwright/test';
import { baseOf, signIn } from './helpers';

// Parcours complet du nouveau web sur le VRAI backend (pas de MSW), avec l'émulateur Firestore et le faux Ollama :
// connexion, setup, 5 questions avec feedback, résultats, historique. Ne s'exécute que dans le projet « new-real ».
// Il crée une session pour parity-setup : réinitialiser les données avant la comparaison de captures (npm run parity:compare le fait).

test('parcours réel : connexion, setup, 5 questions, résultats, historique', async ({ page }, info) => {
  test.setTimeout(120_000);
  await signIn(page, info, 'parity-setup@example.com');
  await expect(page).toHaveURL(`${baseOf(info)}/dashboard`);

  await page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name: 'Practice' }).click();
  await page.getByRole('button', { name: /Configure Manually/ }).click();
  await page.getByRole('button', { name: /Technical/ }).click();
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByLabel('Target job position').fill('Real Flow Engineer');
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByRole('button', { name: /Mid-level/ }).click();
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByLabel('Number of questions').fill('5');
  await page.getByRole('button', { name: 'Next →' }).click();
  await page.getByRole('button', { name: 'Launch Interview' }).click();

  await expect(page).toHaveURL(/\/session\/[0-9a-f-]{36}$/);
  for (let i = 1; i <= 5; i++) {
    await expect(page.getByTestId('question-index')).toHaveText(String(i));
    await page.getByLabel('Your answer').fill(`Answer ${i}: I would cache hot data and shard by tenant.`);
    await expect(page.getByRole('button', { name: 'Send answer' })).toBeEnabled();
    await page.getByRole('button', { name: 'Send answer' }).click();
    await expect(page.locator('#sessionBody')).toHaveClass(/has-feedback/, { timeout: 30_000 });
    await page.getByRole('button', { name: /Next Question|View Results|Finish/ }).click();
  }

  await expect(page).toHaveURL(/\/results\/[0-9a-f-]{36}$/, { timeout: 30_000 });
  await expect(page.getByTestId('overall-score')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Session Summary' })).toBeVisible();
  await page.getByRole('button', { name: /Question 3/ }).click();
  await expect(page.getByText('Answer 3: I would cache hot data')).toBeVisible();

  await page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name: 'History' }).click();
  await expect(page.getByRole('cell', { name: 'Real Flow Engineer' })).toBeVisible();
  await page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name: 'Progress' }).click();
  await expect(page.locator('canvas[aria-label="Score trend"]')).toBeVisible();
});
