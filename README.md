# InterviewAI

> Simulateur d'entretiens d'embauche assisté par IA. L'IA génère les questions selon le type d'entretien et le niveau, évalue la réponse (écrite ou orale) sur plusieurs critères, puis rend un feedback détaillé avec une réponse modèle. Disponible sur le web et sur Android.

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-5-3178C6?logo=typescript&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white)
![Firestore](https://img.shields.io/badge/Firestore-FFCA28?logo=firebase&logoColor=black)
![IA](https://img.shields.io/badge/IA-Claude_%7C_Ollama-D97757)
![Monitoring](https://img.shields.io/badge/Monitoring-Prometheus_%2B_Grafana-E6522C?logo=prometheus&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

<!-- Captures : ajouter docs/screenshots/web-session.png et docs/screenshots/android.png puis décommenter
<p align="center">
  <img src="docs/screenshots/web-session.png" width="62%" />
  <img src="docs/screenshots/android.png" width="28%" />
</p>
-->

Projet de fin d'année (PFA), ENSIAS, 2026.

> **Version 2.0** : l'application JEE d'origine a été migrée vers un backend **Spring Boot en architecture hexagonale** et un frontend **React + TypeScript**, sans changer le contrat d'API de l'application Android. L'ancienne version est conservée dans [`legacy/`](legacy) comme **archive de référence** (lecture seule). Détails, décisions et écarts assumés : [MIGRATION_PLAN.md](MIGRATION_PLAN.md) ; notes de version : [RELEASE_NOTES.md](RELEASE_NOTES.md).

## Fonctionnalités

**Entraînement**
- Sessions configurables : type d'entretien (**technique**, **RH**, **métier**) et niveau (**junior**, **confirmé**, **senior**)
- Questions générées par l'IA pour le poste visé
- Réponse au clavier ou **à la voix** (reconnaissance vocale sur Android), avec un minuteur par question
- **Évaluation multicritère** de chaque réponse : pertinence, clarté, profondeur, vocabulaire, exemples, puis note globale, points forts, axes d'amélioration, conseils concrets et réponse modèle
- **Difficulté adaptative** : l'IA recommande le niveau de la question suivante
- **Analyse de CV** : import d'un PDF, extraction du texte (PDFBox) et retour de l'IA

**Suivi**
- Historique détaillé des sessions, graphiques de progression, profil utilisateur

**Administration**
- Tableau de bord global, gestion des utilisateurs (création, modification, promotion ou rétrogradation, suppression) et des sessions

**Côté ingénierie**
- **Architecture hexagonale** : domaine et cas d'usage en Java pur, adaptateurs (REST, Firestore, IA, PDF, sécurité) isolés, règles vérifiées par ArchUnit
- **Fournisseur d'IA interchangeable** : Claude (API Anthropic) ou **Ollama en local** (`mistral:7b`), au choix par variable d'environnement ou par l'en-tête `X-AI-Provider`
- **Endpoint de benchmark** qui compare côte à côte la latence et les réponses des deux fournisseurs
- **Observabilité** : métriques au format Prometheus et dashboard Grafana de performance de l'IA provisionné automatiquement
- **Une seule API REST sécurisée par JWT**, partagée par le web et le mobile (contrat Android figé, `backend/docs/openapi.yaml`)
- **Recette de parité** avec l'ancienne version : captures d'écran comparées et 83 appels d'API rejoués sur les deux backends ([`infra/parity/`](infra/parity))

## Architecture

```mermaid
flowchart LR
    W[Web<br/>React + TypeScript<br/>nginx :8081] -->|/interview-ai/api| R
    A[App Android<br/>Kotlin + Compose] -->|REST + JWT :8080| R
    subgraph B[Backend Spring Boot · hexagonal]
        R[adapter-rest] --> U[application<br/>cas d'usage]
        U --> D[domain]
        U --> AI[adapter-ai]
        U --> FS[adapter-firestore]
        U --> PDF[adapter-pdf]
        R --> SEC[adapter-security<br/>JWT]
    end
    AI --> C[Claude API]
    AI --> O[Ollama local]
    FS --> DB[(Firestore)]
    P[Prometheus] -->|scrape /api/metrics| R
    G[Grafana] --> P
```

## Stack technique

| Partie | Technologies |
|---|---|
| Backend (`backend/`) | Java 21, Spring Boot 4.2, architecture hexagonale (8 modules Maven), Spring Security sans état, Firebase Admin (Firestore), JJWT, Apache PDFBox, Micrometer + Prometheus, springdoc (OpenAPI), JUnit 5, ArchUnit, JaCoCo |
| Web (`web/`) | React 19, TypeScript strict, Vite, React Router, TanStack Query, Chart.js, CSS vanilla (design system du legacy), Vitest, MSW, Playwright, axe-core |
| IA | Claude (API Anthropic) ou Ollama (`mistral:7b`), derrière une interface `AIProvider` commune |
| Mobile (`android/`) | Kotlin, Jetpack Compose, MVVM, Hilt, Retrofit + OkHttp, Navigation Compose, DataStore, graphiques Vico, `SpeechRecognizer` |
| Infra (`infra/`) | Docker (build multi-stage), Docker Compose : backend, web (nginx), Ollama, Prometheus, Grafana |
| Archive (`legacy/`) | Jakarta EE 10 (JAX-RS, CDI, JSF 4), Tomcat 10 : version d'origine, conservée comme référence |

## Démarrage rapide

**Prérequis** : Docker, et un projet Firebase avec Firestore activé (ou l'émulateur Firestore pour essayer sans compte).

```bash
git clone https://github.com/MaestroAiman/interview-ai.git
cd interview-ai/infra
cp .env.example .env    # renseigner JWT_SECRET, METRICS_TOKEN, GRAFANA_ADMIN_PASSWORD (openssl rand -base64 64)
# placer la clé de service Firebase dans infra/secrets/firebase-service-account.json
docker compose up --build -d
```

| Service | URL |
|---|---|
| Application web | http://localhost:8081 |
| API (Android et web) | http://localhost:8080/interview-ai/api |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |

Par défaut, l'IA est **Ollama** (`AI_PROVIDER=ollama`) : le modèle `mistral:7b` (~4 Go) est téléchargé au premier lancement. Pour utiliser Claude : `AI_PROVIDER=claude` et `ANTHROPIC_API_KEY`. Pour essayer sans Firebase : `docker compose -f docker-compose.yml -f docker-compose.emulator.yml up --build -d`. Guide complet (variables, secrets, dépannage) : [infra/README.md](infra/README.md).

**Développement** : backend `mvn -B verify` dans `backend/` ([backend/README.md](backend/README.md)) ; web `npm run dev` dans `web/`, ou `npm run dev:mock` sans backend ([web/README.md](web/README.md)).

**Application Android** : ouvrir `android/` dans Android Studio, ajouter le fichier `app/google-services.json` de votre projet Firebase, puis lancer sur un émulateur. L'API est attendue sur `http://10.0.2.2:8080/interview-ai/api/` (l'adresse de l'hôte vue depuis l'émulateur) : l'adresse, le port et le contrat sont inchangés depuis la version JEE.

## Structure du dépôt

```
interview-ai/
├── backend/         # Spring Boot, architecture hexagonale
│   ├── interview-domain/            # modèle et règles métier (Java pur)
│   ├── interview-application/       # cas d'usage, ports entrants et sortants (Java pur)
│   ├── interview-adapter-rest/      # contrôleurs, DTO, erreurs, contrat OpenAPI
│   ├── interview-adapter-security/  # JWT, BCrypt, filtre d'authentification
│   ├── interview-adapter-firestore/ # repositories Firestore
│   ├── interview-adapter-ai/        # Claude, Ollama, prompts, métriques
│   ├── interview-adapter-pdf/       # extraction du texte des CV
│   └── interview-bootstrap/         # démarrage, câblage, tests d'architecture
├── web/             # React + TypeScript, servi par nginx
├── infra/           # Docker Compose, Prometheus, Grafana, harnais de parité (infra/parity)
├── android/         # application Android (Kotlin, Compose), contrat d'API inchangé
├── legacy/          # archive : application JEE d'origine (lecture seule)
└── MIGRATION_PLAN.md
```

---

Réalisé par [**Aiman**](https://github.com/MaestroAiman), élève ingénieur Data Science & Software Engineering à l'ENSIAS.
