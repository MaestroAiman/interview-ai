/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// En développement, l'API Spring Boot tourne sur 8080 sous le même contexte que le legacy (§7.2).
const backend = process.env.BACKEND_URL ?? 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/interview-ai/api': { target: backend, changeOrigin: true },
    },
  },
  build: {
    sourcemap: true,
    // Polices toujours servies en fichiers : la CSP de nginx n'autorise pas font-src data:.
    assetsInlineLimit: (file) => (/\.woff2?$/.test(file) ? false : undefined),
  },
  test: {
    globals: true,
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    include: ['src/**/*.test.{ts,tsx}'],
    css: false,
  },
});
