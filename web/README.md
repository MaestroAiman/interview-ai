# web — React + TypeScript + CSS vanilla

Nouveau frontend d'InterviewAI. Il remplace les vues JSF de [`../legacy`](../legacy) et reprend le même design system. Feuille de route, design system et spécifications des pages : [`../MIGRATION_PLAN.md`](../MIGRATION_PLAN.md) (§7, phases 5 et 6).

État : **phase 5 faite** (coquille navigable : layout, routes, gardes, connexion et inscription). Les autres pages arrivent en phase 6 ; elles affichent pour l'instant un emplacement.

## Démarrer

Node 22 ou plus récent.

```bash
npm install
npm run dev        # http://localhost:5173, API relayée vers http://localhost:8080 (backend Spring Boot)
npm run dev:mock   # sans backend : API simulée dans le navigateur par MSW
```

Comptes du mode `dev:mock` : `ana@example.com` (USER) et `admin@example.com` (ADMIN), mot de passe `password`.

`BACKEND_URL` change la cible du proxy (`BACKEND_URL=http://localhost:8090 npm run dev`).

## Scripts

| Script                                        | Rôle                                                                                 |
| --------------------------------------------- | ------------------------------------------------------------------------------------ |
| `npm run lint` / `format:check` / `typecheck` | ESLint (typescript-eslint, react-hooks, jsx-a11y), Prettier, `tsc` strict            |
| `npm test`                                    | Vitest + Testing Library, API simulée par MSW (`src/mocks`)                          |
| `npm run e2e`                                 | Playwright sur `dev:mock` (`npx playwright install chromium` la première fois)       |
| `npm run build`                               | Bundle de production dans `dist/`                                                    |
| `npm run api:types`                           | Régénère `src/api/schema.d.ts` depuis `../backend/docs/openapi.yaml` (vérifié en CI) |

## Organisation

- `src/api` : client `fetch` (§7.8 : cookie, `X-Requested-With`, `X-AI-Provider`, `ApiError`, événement 401), types générés et alias (`types.ts`), un fichier par domaine dans `endpoints/`.
- `src/auth` : session courante (`useCurrentUser`, requête `['me']` sur `GET /api/profile`), intercepteur 401, gardes `RequireAuth`, `RequireAdmin`, `RedirectIfAuthenticated`, déconnexion.
- `src/components/layout` : `AppLayout`, `Sidebar` et `Topbar` (copies des templates JSF), `AuthLayout`.
- `src/styles` : `tokens.css` (`:root` du legacy), `reboot.css` et `utilities.css` (extraits de Bootstrap 5.3.0 par `scripts/extract-bootstrap.mjs`, seules les classes utilisées), `main.css`, `auth.css` et `session.css` copiés du legacy (adaptations regroupées en fin de `main.css`).
- `src/router.tsx` : routes de §7.3 et titres d'onglet repris des vues JSF.

## Image Docker

`docker build -t interview-ai-web .` produit une image nginx (non root, port 8080) qui sert la SPA, relaie `/interview-ai/api/` vers `backend:8080` (délais de 600 s, 10 Mo), redirige les anciennes URL `*.xhtml` et pose les en-têtes de sécurité (CSP stricte, sans `data:` pour les polices).
