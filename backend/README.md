# backend — Spring Boot (architecture hexagonale)

Nouveau backend d'InterviewAI, en cours de construction. Il remplace l'application Jakarta EE conservée dans [`../legacy`](../legacy).

Feuille de route, contrat d'API Android à préserver et architecture cible : [`../MIGRATION_PLAN.md`](../MIGRATION_PLAN.md) (§4, §6, phases 1 à 4).

## Modules

| Module | Rôle |
|---|---|
| `interview-domain` | Modèle, politiques métier et exceptions, en Java pur |
| `interview-application` | Cas d'usage (ports entrants), ports sortants et services, en Java pur |
| `interview-adapter-*` | Adaptateurs : `security`, `firestore`, `pdf`, `ai` (faits, phase 3) et `rest` (fait, phase 4 ; contrat figé dans `docs/openapi.yaml`) |
| `interview-bootstrap` | Application Spring Boot : configuration, câblage, tests ArchUnit |

## Commandes

Prérequis : Java 21 et Maven 3.9.

```powershell
mvn -B verify
```

```powershell
docker build -t interview-ai-backend backend/
```

Au démarrage, `JWT_SECRET` (Base64, le même que le legacy) et `METRICS_TOKEN` sont obligatoires. Les autres variables reprennent celles du legacy (`AI_PROVIDER`, `ANTHROPIC_API_KEY`, `OLLAMA_API_URL`…) : voir `interview-bootstrap/src/main/resources/application.yml`.
