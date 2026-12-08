import { expect, type Locator, type Page, type TestInfo } from '@playwright/test';

// Outils communs aux tests de captures. Les projets « legacy » (JSF) écrivent la référence, les projets « new » (React) la comparent.
// Données : infra/parity/seed.mjs (parity-user, parity-admin, mêmes sessions pour les deux applications).
// Écarts assumés E1 à E10 (§7.10) : les dates, le minuteur et les graphiques sont masqués ; les écrans où
// un écart assumé change le contenu (feedback de session E1/E2, résultats E3/E4) sont capturés à part.

const PASSWORD = 'password123';
const API = process.env.API_URL ?? 'http://127.0.0.1:8080/interview-ai/api';

type Target = 'legacy' | 'new';
export const targetOf = (info: TestInfo): Target =>
  info.project.name.startsWith('legacy') ? 'legacy' : 'new';
export const baseOf = (info: TestInfo) => info.project.metadata.baseURL as string;

export async function apiToken(email: string): Promise<string> {
  const res = await fetch(`${API}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password: PASSWORD }),
  });
  return ((await res.json()) as { token: string }).token;
}

export async function sessionIds() {
  const token = await apiToken('parity-user@example.com');
  const res = await fetch(`${API}/history?page=0&size=50`, { headers: { Authorization: `Bearer ${token}` } });
  const { sessions } = (await res.json()) as { sessions: { id: string; status: string; position: string }[] };
  return {
    completed: sessions.find((s) => s.position === 'Backend Engineer' && s.status === 'COMPLETED')!.id,
  };
}

export async function signIn(page: Page, info: TestInfo, email: string) {
  const base = baseOf(info);
  if (targetOf(info) === 'legacy') {
    await page.goto(`${base}/login.xhtml`);
    await page.locator('[id="loginForm:email"]').fill(email);
    await page.locator('[id="loginForm:password"]').fill(PASSWORD);
    await page.getByRole('button', { name: 'Sign In' }).click();
    await page.waitForURL(/dashboard/);
  } else {
    await page.goto(`${base}/login`);
    await page.getByLabel('Email').fill(email);
    await page.getByLabel('Password', { exact: true }).fill(PASSWORD);
    await page.getByRole('button', { name: 'Sign In' }).click();
    await page.waitForURL(/\/dashboard$/);
  }
}

/** Même URL dans les deux applications : [legacy, nouveau]. */
export async function open(page: Page, info: TestInfo, legacyPath: string, newPath: string) {
  await page.goto(baseOf(info) + (targetOf(info) === 'legacy' ? legacyPath : newPath));
}

/**
 * Neutralise ce qui varie d'une exécution à l'autre ou relève d'un écart assumé : les dates (E9), les
 * identifiants et l'ordre des utilisateurs sont normalisés dans les deux applications (pour que les
 * colonnes aient la même largeur) ; le minuteur, le texte de la question (E1 : questions du parcours classique
 * contre adaptatif) et les graphiques (E5) sont masqués.
 */
export async function maskables(page: Page): Promise<Locator[]> {
  await page.evaluate(() => {
    document.querySelectorAll('table').forEach((table) => {
      const heads = Array.from(table.querySelectorAll('th')).map((th) => th.textContent?.trim() ?? '');
      const body = table.querySelector('tbody');
      const rows = Array.from(body?.querySelectorAll('tr') ?? []);
      heads.forEach((head, i) => {
        // Dates (E9) et identifiants (UUID tirés au hasard à chaque réinitialisation des données).
        const placeholder = /^(date|started|joined)/i.test(head)
          ? '2026-01-01T00:00:00.000Z'
          : /^user id/i.test(head)
            ? '00000000…'
            : null;
        if (placeholder) rows.forEach((tr) => tr.children[i] && (tr.children[i].textContent = placeholder));
      });
      // Liste des utilisateurs : l'ordre de Firestore suit l'id du document, donc change à chaque jeu de données.
      const emailCol = heads.findIndex((head) => /^email$/i.test(head));
      if (body && emailCol >= 0) {
        rows
          .sort((a, b) =>
            (a.children[emailCol]?.textContent ?? '').localeCompare(b.children[emailCol]?.textContent ?? ''),
          )
          .forEach((tr) => body.appendChild(tr));
      }
    });
  });
  return [page.locator('.session-mf-timer, .question-current-text, canvas')];
}

export async function settle(page: Page) {
  await page.waitForLoadState('networkidle');
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(1500); // fin des animations Chart.js
}

/**
 * `fullPage` : en largeur étroite on capture la page entière, sauf pour les pages publiques (login, register,
 * erreur) : leur `body` est en `overflow: hidden`, la page ne défile pas, et la largeur du document (faisceaux
 * décoratifs qui dépassent) n'est pas ce que voit l'utilisateur.
 */
export async function shot(page: Page, name: string, fullPage = !!process.env.PARITY_WIDTH) {
  await settle(page);
  await expect(page).toHaveScreenshot(`${name}.png`, {
    mask: await maskables(page),
    fullPage,
  });
}
