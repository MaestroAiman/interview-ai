# Harnais de parité legacy / nouveau (MIGRATION_PLAN.md §9)

Lance l'application JEE d'origine (`legacy/`) et le nouveau backend + web sur **la même base** (émulateur
Firestore), le **même faux Ollama** et le **même `JWT_SECRET`**, pour :

1. **Comparer les écrans** : captures du legacy (références) contre le nouveau web (`web/e2e/parity/`).
2. **Comparer l'API** : le même scénario de 83 cas rejoué sur les deux backends (`contract.mjs`).

Rien ne touche la vraie base Firebase : le compte de service est un **faux** (clé RSA jetable générée
par `make-fake-service-account.sh`, dans `secrets/`, ignoré par git) et l'émulateur est la seule base.

## Prérequis

- Docker, Node 22, Java 17 + Maven (pour construire le legacy).
- `legacy/target/interview-ai/` : le WAR éclaté du legacy (`mvn -f legacy/pom.xml package`, voir `legacy/`).
- Les ports 8081 (web), 8090 (legacy) et 8086 (émulateur, sur `127.0.0.1`) libres. Le backend écoute sur
  `BACKEND_PORT` (8080 par défaut) ; si 8080 est pris : `BACKEND_PORT=8082`.

## Lancer

```powershell
bash infra/parity/make-fake-service-account.sh
docker compose -f infra/parity/docker-compose.yml up -d --build
```

Ne jamais utiliser `down -v` ici : le volume des modèles Ollama est partagé avec la stack principale.
Arrêt : `docker compose -f infra/parity/docker-compose.yml down`.

## Comparer l'API (§9.2)

```powershell
cd infra/parity
$env:API_URL = 'http://127.0.0.1:8080/interview-ai/api'   # ou le port de BACKEND_PORT
node seed.mjs
$env:NEW_API = $env:API_URL
node contract.mjs
```

`contract.mjs` rejoue le scénario sur le legacy (`LEGACY_API`, défaut `:8090`) puis, après réinitialisation
des données, sur le nouveau (`NEW_API`). Comparés : statut, présence d'un corps, JSON normalisé (ids, dates,
jetons, latences, compteur du faux Ollama). Permis sans échec : champs **ajoutés** par le nouveau (P1), et
page d'erreur HTML de Tomcat remplacée par un corps vide ou JSON (même statut). Code de sortie 1 au moindre
autre écart. `--write-reference` écrit en plus `contract-reference.json`.

Les cas couvrent : authentification, profil, sessions adaptatives (validation, idempotence, fin, propriété),
parcours classique, historique paginé, analyse de CV (PDF généré, 5 Mo, faux PDF), santé de l'IA, fournisseur
`claude` sans clé, administration (création, doublon, rôles, auto-suppression), jetons croisés legacy / nouveau.

## Comparer les écrans (§9.1)

```powershell
cd web
npm run parity:capture   # réinitialise les données, capture le legacy dans e2e/parity/baseline/ (versionné)
npm run parity:compare   # réinitialise les données, compare le nouveau web aux références
```

Largeurs étroites (le legacy n'a pas de menu mobile, mais sa mise en page se replie) : `PARITY_WIDTH=768` ou `390`,
page entière, références dans `e2e/parity/baseline-768/` et `baseline-390/`. Capture et comparaison avec les mêmes
projets, par exemple (PowerShell) :

```powershell
$env:PARITY_WIDTH = '768'
npm run parity:capture    # références du legacy
npm run parity:compare    # nouveau web
```

Parcours fonctionnel complet du nouveau web sur le vrai backend (sans MSW : connexion, setup, 5 questions avec
feedback, résultats, historique, progression) : `npm run parity:real`.

Tolérance : 1 % de pixels (`PARITY_MAX_DIFF=0.0001` pour le mode strict). Les dates, le minuteur, le texte de
la question et les graphiques sont masqués ou normalisés. En cas d'écart, Playwright écrit l'image obtenue et
la différence dans `web/test-results/` (rapport : `web/parity-report/`).

Écarts attendus : texte légèrement différent au pixel près (anticrénelage) sur Login, Register et la page
d'erreur ; Results et Results (détail ouvert) à cause des écarts assumés E2, E3 et E4 (§7.10). Tout autre
écart visible est un bug de parité.
