import { expect, test } from '@playwright/test';

// Coquille de la phase 5 sur l'API simulée (MSW dans le navigateur, `npm run dev:mock`).

test('connexion, navigation dans la sidebar et déconnexion', async ({ page }) => {
  await page.goto('/dashboard');
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();

  await page.getByLabel('Email').fill('ana@example.com');
  await page.getByLabel('Password', { exact: true }).fill('password');
  await page.getByRole('button', { name: 'Sign In' }).click();

  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page).toHaveTitle('Dashboard — InterviewAI');
  const nav = page.getByRole('navigation', { name: 'Main' });
  await expect(nav.getByRole('link', { name: 'Admin' })).toHaveCount(0);

  for (const [label, path] of [
    ['Practice', '/setup'],
    ['Progress', '/progress'],
    ['History', '/history'],
    ['Profile', '/profile'],
  ] as const) {
    await nav.getByRole('link', { name: label }).click();
    await expect(page).toHaveURL(new RegExp(`${path}$`));
    await expect(nav.getByRole('link', { name: label })).toHaveClass(/active/);
  }

  await page.getByRole('button', { name: 'Logout' }).click();
  await expect(page).toHaveURL(/\/login$/);
});

test('rendu du design system : polices, couleurs et sidebar du legacy', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel('Email').fill('admin@example.com');
  await page.getByLabel('Password', { exact: true }).fill('password');
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(
    page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name: 'Users' }),
  ).toBeVisible();

  const styles = await page.evaluate(() => {
    const css = (selector: string, pseudo?: string) => {
      const element = document.querySelector(selector);
      if (!element) throw new Error(`${selector} absent`);
      return getComputedStyle(element, pseudo);
    };
    return {
      bodyFont: css('body').fontFamily,
      bodyBg: css('body').backgroundColor,
      sidebarWidth: css('.sidebar').width,
      activeLinkBg: css('.nav-link.active').backgroundColor,
      topbarBg: css('.topbar').backgroundColor,
      iconFont: css('.bi', '::before').fontFamily,
    };
  });
  expect(styles).toEqual({
    bodyFont: '"DM Sans", sans-serif',
    bodyBg: 'rgb(10, 14, 26)',
    sidebarWidth: '240px',
    activeLinkBg: 'rgb(17, 24, 39)',
    topbarBg: 'rgb(17, 24, 39)',
    iconFont: 'bootstrap-icons',
  });
  expect(await page.evaluate(() => document.fonts.check('16px "DM Sans"'))).toBe(true);
});

test("page d'erreur sur une route inconnue", async ({ page }) => {
  await page.goto('/does-not-exist');
  await expect(page.getByRole('heading', { name: 'Something went wrong' })).toBeVisible();
  await expect(page.getByRole('link', { name: /Go Home/ })).toHaveAttribute('href', '/login');
});
