import { defineConfig, devices } from '@playwright/test';

// Captures comparées legacy / nouveau web (MIGRATION_PLAN.md §9.1, ligne « Visuel »).
// Il faut le harnais lancé : voir infra/parity/README.md.
//
//   npm run parity:capture   réinitialise les données, capture le legacy -> e2e/parity/baseline/ (références versionnées)
//   npm run parity:compare   réinitialise les données, compare le nouveau web aux références
// API_URL (défaut http://127.0.0.1:8080/interview-ai/api) désigne le nouveau backend, pour lire les ids de session.
//
// Les projets « legacy » et « new » partagent les mêmes noms de captures : le premier écrit les références
// (--update-snapshots), le second les compare. En cas d'écart, Playwright écrit l'image obtenue et
// l'image de différence dans test-results/.
const LEGACY_URL = process.env.LEGACY_URL ?? 'http://127.0.0.1:8090/interview-ai';
const WEB_URL = process.env.WEB_URL ?? 'http://127.0.0.1:8081';
// PARITY_WIDTH (ex. 768 ou 390) compare la mise en page responsive : page entière, références dans baseline-<largeur>/.
const WIDTH = Number(process.env.PARITY_WIDTH ?? 1440);
const HEIGHT = WIDTH === 1440 ? 900 : 844;

export default defineConfig({
  testDir: './e2e/parity',
  snapshotPathTemplate: `{testDir}/baseline${WIDTH === 1440 ? '' : `-${WIDTH}`}/{arg}{ext}`,
  fullyParallel: true,
  workers: 3,
  retries: 0,
  reporter: [['list'], ['html', { open: 'never', outputFolder: 'parity-report' }]],
  timeout: 60_000,
  expect: {
    toHaveScreenshot: {
      // 1 % de pixels de différence au plus (§9.1).
      maxDiffPixelRatio: Number(process.env.PARITY_MAX_DIFF ?? 0.01),
      animations: 'disabled',
      caret: 'hide',
    },
  },
  use: {
    ...devices['Desktop Chrome'],
    viewport: { width: WIDTH, height: HEIGHT },
    deviceScaleFactor: 1,
    reducedMotion: 'reduce',
    locale: 'en-US',
    timezoneId: 'Europe/Paris',
  },
  // Écrans en lecture seule d'abord, puis le parcours qui crée une session (dépendance) : sinon les
  // écrans d'administration verraient des sessions qui apparaissent pendant la capture.
  projects: [
    { name: 'legacy', testMatch: 'screens.spec.ts', metadata: { baseURL: LEGACY_URL } },
    {
      name: 'legacy-flow',
      testMatch: 'flow.spec.ts',
      dependencies: ['legacy'],
      metadata: { baseURL: LEGACY_URL },
    },
    { name: 'new', testMatch: 'screens.spec.ts', metadata: { baseURL: WEB_URL } },
    { name: 'new-flow', testMatch: 'flow.spec.ts', dependencies: ['new'], metadata: { baseURL: WEB_URL } },
    // Parcours fonctionnel complet du nouveau web sur le vrai backend (aucune capture) : npm run parity:real.
    { name: 'new-real', testMatch: 'real.spec.ts', metadata: { baseURL: WEB_URL } },
  ],
});
