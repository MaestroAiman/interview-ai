import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { mockDb } from '../mocks/handlers';
import { server } from './server';

// jsdom n'a pas d'origine HTTP par défaut pour fetch : on la fixe pour les URL relatives.
const origin = 'http://localhost';
const nativeFetch = globalThis.fetch;
globalThis.fetch = (input, init) =>
  nativeFetch(typeof input === 'string' && input.startsWith('/') ? `${origin}${input}` : input, init);

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }));
afterEach(() => {
  cleanup();
  server.resetHandlers();
  mockDb.reset();
  localStorage.clear();
});
afterAll(() => server.close());
