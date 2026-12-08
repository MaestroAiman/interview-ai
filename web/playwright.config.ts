import { defineConfig, devices } from '@playwright/test';

// E2E sur le serveur Vite en mode « mock » : l'API est simulée par MSW dans le navigateur (src/mocks).
export default defineConfig({
  testDir: './e2e',
  // Les tests de parité (e2e/parity) exigent le legacy lancé : ils ont leur config, playwright.parity.config.ts.
  testIgnore: '**/parity/**',
  fullyParallel: true,
  // Le serveur Vite de développement se charge mal avec plus de 3 navigateurs en parallèle.
  workers: 3,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? 'github' : 'list',
  use: {
    baseURL: 'http://localhost:5174',
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } } },
  ],
  webServer: {
    command: 'npm run dev:mock -- --port 5174 --strictPort',
    url: 'http://localhost:5174',
    reuseExistingServer: !process.env.CI,
  },
});
