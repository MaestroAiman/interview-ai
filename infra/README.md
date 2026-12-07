# Infrastructure InterviewAI (Docker Compose)

Stack complète de la nouvelle application : backend Spring Boot, web React servi par nginx, Ollama, Prometheus et Grafana. Référence : [`MIGRATION_PLAN.md`](../MIGRATION_PLAN.md) §8.

```
Navigateur ─► web (nginx :8081) ──/interview-ai/api/──► backend (Spring Boot :8080) ──► Firestore
Android ─────────────────────────────────────────────►  backend :8080                └─► Ollama | API Claude
                                       Prometheus (:9090) ──scrape /interview-ai/api/metrics──► backend
                                       Grafana (:3000) ──► Prometheus
```

## Ports

| Service | Port de l'hôte | Accès | Notes |
|---|---|---|---|
| `backend` | **8080** | toutes interfaces | Même port et même contexte (`/interview-ai`) que le legacy : l'application Android ne change pas (`http://10.0.2.2:8080/interview-ai/api/` depuis l'émulateur). |
| `web` | **8081** (`WEB_PORT`) | toutes interfaces | SPA React ; relaie `/interview-ai/api/` vers le backend (même origine, donc cookie sans CORS). |
| `prometheus` | 9090 | `127.0.0.1` seulement | |
| `grafana` | 3000 | `127.0.0.1` seulement | Tableau de bord « AI Provider Performance Comparison ». |
| `ollama` | 11434 (`OLLAMA_HOST_PORT`) | `127.0.0.1` seulement | |

> Ne lancez pas cette stack en même temps que celle de `legacy/` : les deux publient le port 8080.

## Démarrage

1. **Variables** : copier le modèle puis renseigner au minimum les trois secrets.

   ```powershell
   Copy-Item .env.example .env
   ```

   | Variable | Rôle |
   |---|---|
   | `JWT_SECRET` | Obligatoire, en base64 (`openssl rand -base64 64`). Gardez la valeur du legacy pour que les jetons déjà émis restent valides. |
   | `METRICS_TOKEN` | Obligatoire. Protège `/api/metrics` ; Prometheus le reçoit tel quel, il n'y a plus de fichier `metrics_token.txt` à tenir à jour. |
   | `GRAFANA_ADMIN_PASSWORD` | Obligatoire. Mot de passe de l'utilisateur `admin` de Grafana (`GRAFANA_ADMIN_USER` pour changer l'identifiant). Appliqué à la création du volume : pour le changer ensuite, le modifier dans Grafana ou supprimer le volume `interview-ai_grafana_data`. |
   | `AI_PROVIDER` | `ollama` (défaut) ou `claude`. L'en-tête `X-AI-Provider` envoyé par Android a priorité. |
   | `ANTHROPIC_API_KEY` | Nécessaire seulement pour le fournisseur `claude`. |
   | `OLLAMA_MODEL` | Modèle téléchargé par `ollama-pull` et utilisé par le backend (défaut `mistral:7b`, environ 4 Go). |

   La liste complète, avec les valeurs par défaut, est dans [`.env.example`](.env.example).

2. **Compte de service Firebase** : déposer le fichier dans `infra/secrets/firebase-service-account.json` (ignoré par Git), ou pointer ailleurs avec `FIREBASE_SERVICE_ACCOUNT_FILE`. Il est monté en lecture seule dans `/run/secrets/` du conteneur. Sous Linux, le fichier doit être lisible par l'utilisateur du conteneur (uid 10001) : `chmod 644`.

3. **Lancer** (depuis `infra/`) :

   ```powershell
   docker compose up --build -d
   ```

   Au premier lancement, `ollama-pull` télécharge le modèle ; le backend attend la fin du téléchargement, comme dans le legacy. Les modèles sont stockés dans le volume `interview-ai-ollama-models`, **le même que celui du legacy** : un modèle déjà téléchargé est réutilisé.

4. **Vérifier** : `docker compose ps` (le backend doit être `healthy`), puis ouvrir <http://localhost:8081>.

Arrêt : `docker compose down` (garde tous les volumes). Évitez `docker compose down -v` : il supprimerait aussi le volume `interview-ai-ollama-models` (plusieurs Go à retélécharger, et partagé avec le legacy). Pour repartir de zéro côté monitoring seulement : `docker volume rm interview-ai_prometheus_data interview-ai_grafana_data`.

### Modèle Ollama léger

`mistral:7b` demande environ 4 Go de téléchargement et de la mémoire. Pour essayer la stack sur une machine modeste, choisir un petit modèle dans `.env` (la qualité des questions et des feedbacks baisse en proportion) :

```
OLLAMA_MODEL=llama3.2:3b
```

Pour ne pas utiliser Ollama du tout, mettre `AI_PROVIDER=claude` et renseigner `ANTHROPIC_API_KEY`. Le téléchargement du modèle reste lancé au démarrage du service `ollama-pull`.

### Essayer sans Firebase : l'émulateur Firestore

La surcharge `docker-compose.emulator.yml` remplace Firebase par l'émulateur : aucun compte de service, aucune écriture dans la base réelle.

```powershell
docker compose -f docker-compose.yml -f docker-compose.emulator.yml up --build -d
```

Les données de l'émulateur sont perdues à chaque arrêt du conteneur.

## Surveillance

- **Prometheus** (<http://localhost:9090>) interroge `backend:8080/interview-ai/api/metrics` toutes les 15 s. Le jeton est `METRICS_TOKEN`, écrit dans le conteneur au démarrage. L'état de la cible est visible dans *Status → Targets*.
- **Grafana** (<http://localhost:3000>, utilisateur `admin`) provisionne la source de données Prometheus et le tableau de bord *AI Provider Performance Comparison* (dossier « Interview AI »).

Métriques d'IA (noms, labels et seaux **identiques au legacy**) :

| Métrique | Type | Labels |
|---|---|---|
| `ai_request_duration_seconds` | histogramme | `provider`, `operation` |
| `ai_requests_total` | compteur | `provider`, `operation`, `status` (`success` ou `error`) |
| `ai_prompt_length_chars` | histogramme | `provider`, `operation` |

Les métriques JVM viennent de Micrometer et portent d'autres noms que celles du legacy (ADR-10, D-015). Les trois requêtes du tableau de bord ont été adaptées ; le reste du fichier est identique à `legacy/monitoring/` :

| Panneau | Legacy | Nouveau |
|---|---|---|
| JVM Heap & Non-Heap Memory | `jvm_memory_bytes_used` | `jvm_memory_used_bytes` |
| JVM Threads (courant) | `jvm_threads_current` | `jvm_threads_live_threads` |
| JVM Threads (pic) | `jvm_threads_peak` | `jvm_threads_peak_threads` |

Santé du backend, sans authentification : `GET http://localhost:8080/interview-ai/actuator/health`.

## Secrets

Aucun secret n'est écrit dans les fichiers versionnés. Sont ignorés par Git : `infra/.env`, `infra/secrets/firebase-service-account.json`. Ne copiez jamais les valeurs d'un `.env` dans une issue ou un journal.

## Dépannage

| Symptôme | Cause probable |
|---|---|
| `Définir JWT_SECRET dans infra/.env` au lancement | Le fichier `.env` manque ou n'est pas dans `infra/`. Lancer `docker compose` depuis ce dossier. |
| Le backend reste `unhealthy` ou redémarre | `docker compose logs backend` : compte de service absent ou illisible, `JWT_SECRET` qui n'est pas du base64 valide. |
| Cible Prometheus en `401` | `METRICS_TOKEN` modifié sans recréer le conteneur : `docker compose up -d --force-recreate prometheus`. |
| Panneaux JVM vides dans Grafana | Le tableau de bord de `legacy/monitoring/` utilise les anciens noms : utiliser celui de `infra/`. |
| Analyse de CV ou feedback très lents avec Ollama | Attendu sur CPU. Le web et nginx tolèrent 10 minutes (`proxy_read_timeout 600s`) ; le timeout de lecture du backend est `OLLAMA_READ_TIMEOUT_MS` (300000 par défaut). |
