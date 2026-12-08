# Plan de migration InterviewAI : JEE vers Spring Boot (hexagonal) + React/TypeScript

> **Fil rouge du chantier.** Ce document est la référence pendant tout le développement : on coche les cases au fil de l'eau, on consigne chaque décision dans le §13 et on met à jour le §14 (journal d'avancement) à la fin de chaque session de travail.
>
> Rédigé le 06/12/2026 à partir d'une lecture complète du code de `legacy/` (backend Java, vues JSF, JS, CSS) et du client Android (`android/`).

---

## Sommaire

1. [Objectifs et principes non négociables](#1-objectifs-et-principes-non-négociables)
2. [Organisation du dépôt](#2-organisation-du-dépôt)
3. [Inventaire de l'existant (legacy)](#3-inventaire-de-lexistant-legacy)
4. [Contrat d'API à préserver (Android)](#4-contrat-dapi-à-préserver-android)
5. [Décisions d'architecture (ADR)](#5-décisions-darchitecture-adr)
6. [Architecture cible : backend Spring Boot hexagonal](#6-architecture-cible--backend-spring-boot-hexagonal)
7. [Architecture cible : web React + TypeScript + CSS vanilla](#7-architecture-cible--web-react--typescript--css-vanilla)
8. [Infrastructure, Docker et observabilité](#8-infrastructure-docker-et-observabilité)
9. [Stratégie de tests et harnais de parité](#9-stratégie-de-tests-et-harnais-de-parité)
10. [Phases d'implémentation et checklists](#10-phases-dimplémentation-et-checklists)
11. [Risques et parades](#11-risques-et-parades)
12. [Backlog post-migration](#12-backlog-post-migration)
13. [Registre des décisions](#13-registre-des-décisions)
14. [Journal d'avancement](#14-journal-davancement)

---

## 1. Objectifs et principes non négociables

### Objectifs

- Remplacer l'application **Jakarta EE 10** (JSF 4 + JAX-RS/Jersey + CDI/Weld sur Tomcat 10) par :
  - un **backend Spring Boot** (Java 21) en **architecture hexagonale** (ports et adaptateurs), dans `backend/` ;
  - un **frontend React + TypeScript** stylé en **CSS vanilla** (aucun framework CSS), dans `web/`.
- Reprendre **toutes** les fonctionnalités web existantes, avec le même design system.
- Garder l'**app Android intacte** : aucune ligne de `android/` ne doit changer. Le nouveau backend respecte le contrat HTTP actuel à l'identique.
- Laisser l'application JEE **intacte et exécutable** dans `legacy/`, comme référence de parité.

### Principes

| # | Principe | Conséquence concrète |
|---|---|---|
| P1 | **Contrat Android figé** | Mêmes URL (`http://<hôte>:8080/interview-ai/api/...`), méthodes, noms et types de champs JSON, codes HTTP et corps d'erreur que le legacy (voir §4). Seuls des **ajouts** de champs ou d'endpoints sont permis (Gson ignore les champs inconnus). |
| P2 | **Données partagées** | Même base **Firestore** avec les mêmes collections, noms de champs et types. Legacy et nouveau backend peuvent lire et écrire la même base pendant la transition. |
| P3 | **Jetons interchangeables** | JWT avec le même secret, les mêmes claims et la même durée de vie : un jeton émis par le legacy reste valide sur le nouveau backend. Un utilisateur Android déjà connecté ne doit pas se reconnecter. |
| P4 | **Design system préservé** | Mêmes tokens (couleurs, polices, rayons, ombres), mêmes classes CSS, mêmes écrans. Écart visuel toléré : quasi nul, vérifié par captures comparées (§9). |
| P5 | **Parité d'abord, améliorations ensuite** | Tout écart volontaire au legacy figure dans le tableau des écarts assumés (§7.10) ou dans le registre (§13). Le reste part en backlog (§12). |
| P6 | **Hexagone strict** | Le domaine et l'application ne dépendent ni de Spring, ni de Firestore, ni des SDK d'IA. La règle est vérifiée par ArchUnit dans la CI. |
| P7 | **Legacy en lecture seule** | On ne modifie pas `legacy/`. Seule exception : un correctif bloquant pour le harnais de parité, à consigner au §13. |

---

## 2. Organisation du dépôt

```
interview-ai-work/
├── MIGRATION_PLAN.md          ← ce document
├── README.md                  ← présentation du monorepo (à mettre à jour en phase 9)
├── legacy/                    ← application JEE d'origine, inchangée (ex-backend/)
│   ├── src/main/java/com/pfa/interviewai/...
│   ├── src/main/webapp/...    ← vues JSF, CSS, JS, images (référence du design)
│   ├── monitoring/            ← Prometheus + Grafana (référence)
│   ├── Dockerfile, docker-compose.yml, .env(.example)
├── backend/                   ← NOUVEAU : Spring Boot, architecture hexagonale (Maven multi-module)
├── web/                       ← NOUVEAU : React + TypeScript + Vite, CSS vanilla
├── infra/                     ← NOUVEAU (phase 7) : docker-compose global, nginx, monitoring
└── android/                   ← client mobile Kotlin/Compose, à NE PAS modifier
```

> `git mv backend legacy` a été fait dans le même commit que ce plan. Le dossier a été déplacé en entier, y compris les fichiers non suivis (`.env`, `firebase-service-account.json`, `target/`). Le `docker-compose.yml` du legacy utilise des chemins relatifs à son propre dossier : il fonctionne toujours depuis `legacy/`.

---

## 3. Inventaire de l'existant (legacy)

### 3.1 Architecture actuelle

```
Navigateur ──JSF (cookie interview_jwt)──► Tomcat 10 / Jakarta EE 10
Android  ───REST + Bearer JWT───────────►  ├─ JAX-RS /api/* (Jersey)
                                           ├─ Managed beans JSF (*.xhtml)
                                           ├─ Services CDI ── AIProviderFactory ──► Claude API | Ollama
                                           ├─ Repositories ──────────────────────► Firestore
                                           └─ /api/metrics (Prometheus simpleclient) ◄── Prometheus ◄── Grafana
```

- **Contexte** : `/interview-ai`, port `8080`. JAX-RS est monté sur `/api` (`JaxRsActivator`, avec `MultiPartFeature`).
- **Web (JSF)** : les pages `*.xhtml` sont protégées par `AuthFilter`, qui lit le cookie `interview_jwt`. Les pages `/admin/*` exigent le rôle `ADMIN`, sinon redirection vers `/dashboard.xhtml`. Les pages publiques sont `login`, `register`, `error`, plus `/jakarta.faces*` et `/resources/*`.
- **Particularité importante** : le web JSF n'utilise **pas** le même parcours d'entretien que l'Android.
  - Web : `SetupBean.launch()` appelle `SessionService.startSession()`, qui génère les **N questions d'avance** (mode « classique »). Les réponses passent par `POST /api/session/answer` (`analyzeAnswer`, notes de 0 à 10 : pertinence, clarté, sentiment).
  - Android : parcours **adaptatif**, `POST /api/sessions/start` puis `POST /api/sessions/{id}/answer` (analyse détaillée sur 5 critères notés de 0 à 100, feedback détaillé, question suivante adaptée, synthèse de fin).

### 3.2 Fonctionnalités web, écran par écran

| Écran (URL legacy) | Bean / JS | Contenu et comportement à reproduire |
|---|---|---|
| **Login** (`/login.xhtml`) | `AuthBean.login`, `auth.js` | Carte « glass » avec 4 faisceaux animés (`beam-t/r/b/l`), halos de fond (`::before` / `::after`), logo wordmark, titre « Welcome back », sous-titre « Sign in to continue your practice ». Champs Email et Password avec icône ; la classe `has-value` est ajoutée quand le champ est rempli ; l'œil `bi-eye` / `bi-eye-slash` affiche ou masque le mot de passe. Lien mort « Forgot password? ». Bouton « Sign In » (`btn-light-custom`). Erreur affichée : message de l'exception (« Invalid credentials »). Si `?registered=true` : « Account created! Please sign in. ». Lien « Create one ». Pied de page « InterviewAI · 2026 ». La connexion pose un cookie `interview_jwt` HttpOnly, Path=/, Max-Age 86400, puis redirige vers le dashboard. |
| **Register** (`/register.xhtml`) | `AuthBean.register` | Même carte, logo « mark ». Titre « Create your account », sous-titre « Simulated interviews, detailed feedback on every answer ». Champs Full Name, Email, Password (placeholder « 8 characters minimum », sans validation serveur). Un champ `confirmPassword` caché recopie le mot de passe. Bouton « Create my account ». Après succès : redirection vers `login?registered=true`, **sans connexion automatique**. Erreurs possibles : « Passwords do not match », « Email already registered ». |
| **Layout** (`templates/base`, `sidebar`, `topbar`) | `AuthBean.currentUser` | Sidebar de 240 px, sticky : logo wordmark, libellé « Workspace », liens Dashboard (`bi-house-door`), Practice (`bi-play-circle`), Progress (`bi-graph-up`), History (`bi-clock-history`), Profile (`bi-person`). Si rôle ADMIN : séparateur, puis Admin (`bi-shield-check`) et Users (`bi-people`) en couleur ambre (`admin-link`). Lien actif = classe `active`. Pied : avatar (initiale en majuscule), nom, rôle, bouton logout (`bi-box-arrow-right`). La topbar sticky affiche le nom et l'avatar ; l'emplacement `topbarTitle` n'est jamais rempli. Sous 768 px la sidebar est masquée (aucune navigation mobile). |
| **Dashboard** (`/dashboard.xhtml`) | `DashboardBean`, `charts.js` | En-tête « Good day, {name} » / « Ready to practice today? », bouton « New Interview → ». Bandeau de 4 stats (`stat-row`) : **Sessions** = nombre total ; **Average Score** = moyenne de `overallScore` sur **toutes** les sessions, y compris celles en cours (0), au format `%.1f` suivi de « / 10 » ; **Best Type** = libellé du type **le plus fréquent** (et non le mieux noté), « — » par défaut ; **Day Streak** = nombre de jours consécutifs jusqu'à aujourd'hui avec au moins une session démarrée (fuseau du serveur). Carte « Progress » : courbe Chart.js des sessions COMPLETED avec onglets Last 5 / Last 10 / All, ou le texte « Complete a few sessions… » s'il n'y a aucune session. Carte « Quick Start » : 3 lignes vers `/setup?type=TECHNICAL|HR|DOMAIN`, la première toujours en style `active`. Tableau « Recent Sessions » (les 5 dernières) : Position, Type (libellé), Date (chaîne ISO brute), Score (float brut et mini-barre à `score*10` %), lien « Review » vers les résultats. Sans session : état vide « No sessions yet… » et bouton « Get Started ». |
| **Setup** (`/setup.xhtml`) | `SetupBean`, `setup.js` | **Étape 0 (passerelle)** : deux cartes, « Upload My CV » et « Configure Manually » ; l'indicateur d'étapes est masqué. Si l'URL contient `?type=` valide, on saute directement à l'étape 1 avec ce type présélectionné. **Mode CV** : zone de dépôt (glisser-déposer ou clic), contrôles côté client (`.pdf`, 5 Mo maximum) avec messages « Only PDF files are accepted. » / « File is too large. Maximum allowed size is 5 MB. », aperçu du nom et de la taille en Ko, bouton « Analyse CV → », spinner « Analysing your CV with AI… », appel `POST /api/cv/analyze`. En cas d'erreur, on affiche `{error} Switching to manual setup.` puis on bascule sur l'étape 1 au bout de 2,5 s. En cas de succès, on préremplit type, poste et niveau, on affiche les badges « AI suggested » et la carte « AI Analysis » (raisonnement), puis on passe directement à l'étape 5. **Étapes 1 à 5** : (1) type : 3 cartes Technical (`bi-code-slash`), Human Resources (`bi-chat-square-text`), Domain Specific (`bi-briefcase`) ; (2) poste : champ libre et puces Software Engineer, Data Scientist, Product Manager, DevOps Engineer, UX Designer ; validation `alert('Please enter a job position')` ; (3) niveau : Junior « Entry level position, 0-2 years experience », Mid-level « Intermediate position, 2-5 years experience », Senior « Senior position, 5+ years experience » ; (4) nombre de questions : curseur de 5 à 20 par pas de 5, 10 par défaut, durée affichée « ~{n×2} minutes » ; (5) récapitulatif (codes bruts `TECHNICAL`, `MID`…, nombre de questions) et bouton « Launch Interview ». |
| **Session** (`/session.xhtml?sessionId=`) | `SessionBean`, `session.js`, `session.css` | Mise en page « mode focus » sur la hauteur de l'écran (100vh − 64 px, marge −2rem). En-tête : fil d'Ariane (poste / type · niveau), « QUESTION i / N » avec barre de progression, minuteur circulaire de **60 s** (vert au-dessus de 30 s, ambre au-dessus de 10 s, rose ensuite ; à 0 la réponse est envoyée si elle n'est pas vide), bouton « Quit » vers le dashboard (la session reste IN_PROGRESS). Corps : rappel estompé de la question précédente (« QUESTION i · ANSWERED · score »), avatar « AI » avec la question courante, zone de saisie (bouton micro, textarea, bouton envoyer, indication « Type or speak your answer · Ctrl+Enter to send »). Micro : Web Speech API, `lang=fr-FR`, `interimResults`, non continu, animation de pulsation ; navigateur non compatible : `alert('Voice recognition is not supported in this browser. Use Chrome.')`. Après envoi, un **panneau de feedback** de 400 px s'ouvre en transition (`#sessionBody.has-feedback`) : anneau de score (`overallScore` sur 10, vert à partir de 7, ambre à partir de 5, rose sinon), barres Relevance / Clarity / Sentiment, commentaire (`shortComment`), encadré « To improve » (`improvements`), bouton « Next Question → ». S'il n'y a plus de question, redirection vers les résultats au bout d'1 s. **Reprise** : quand `questionIndex > 1`, la page appelle `GET /api/sessions/{id}` pour réafficher la dernière question répondue. |
| **Results** (`/results.xhtml?sessionId=`) | `ResultsBean` | En-tête « Session Results » (poste · type · niveau) et bouton « New Session ». Carte du score : grand anneau (`stroke-dasharray = overallScore*32.67 326.7`, valeur `%.1f`), « Out of 10, across all questions ». Critères : barres Relevance / Clarity / Sentiment (moyennes de la session). « Answer Breakdown » : une ligne par feedback (ordre Firestore), « 01 · Question 1 », mini-barre et score ; un clic déplie la réponse, les 3 scores sur 10, Strengths, Improvements et Suggested answer. **Aucun contrôle de propriété** : tout utilisateur connecté peut voir n'importe quelle session à partir de son id. |
| **History** (`/history.xhtml`) | `HistoryBean` | Bouton « New Session ». Tableau de **toutes** les sessions (de la plus récente à la plus ancienne) : Position, Type, Difficulty, Questions, Status (badge Completed, sinon « In Progress », y compris pour ABANDONED), Score (`x.x/10` ou « — »), Date (ISO brute), action « Review » si COMPLETED, sinon « Resume » (renvoie vers la session). État vide prévu. |
| **Progress** (`/progress.xhtml`) | `ProgressBean`, `charts.js` | Carte « Score Trend » : courbe (« Overall Score », `#3B82F6`, remplissage `rgba(59,130,246,.1)`, tension 0.4, y de 0 à 10). Carte « Sessions Overview » : barres colorées selon le score (≥ 7 émeraude, ≥ 5 ambre, sinon rose, opacité 0.6, `borderRadius` 6). Données : sessions COMPLETED, libellés « Session 1..n ». |
| **Profile** (`/profile.xhtml`) | `ProfileBean` | Carte de 640 px : grand avatar (72 px), nom, badge du rôle. Nom et email désactivés ; « Target Position » modifiable ; bouton « Save Changes » ; message « Profile updated. » ou l'erreur. |
| **Admin Dashboard** (`/admin/dashboard.xhtml`) | `AdminBean` | 4 cartes : Total Users ; Completed (`#22c55e`) ; In Progress (`#f59e0b`) ; Avg Score (`#60a5fa`, `%.1f` ou « — »). Tableau « All Sessions » : User ID (8 premiers caractères suivis de « … », **triable** : un clic sur la colonne alterne asc/desc ; tri par défaut `startedAt` desc), Position, Type (badge `badge-technical/hr/domain` avec emoji 💻🤝📊 et libellé), Difficulty, Score (`x.x/10`, ou `—/10` si la session n'est pas COMPLETED), Status (enum brut), Started, bouton « Review » (si COMPLETED), bouton « Delete » avec confirmation « Permanently delete this session and all its questions, answers and feedback? ». |
| **Admin Users** (`/admin/users.xhtml`) | `AdminBean` | « N registered users ». Bandeaux succès (vert) et erreur (rouge). Bouton « + Add New User », masqué pendant l'édition. Formulaire de création en 2 colonnes : Name*, Email*, Password*, Role (USER/ADMIN), Target Position ; Save / Cancel. Formulaire d'édition : Name, Email, Role, Target Position. Tableau : Name, Email, Role (ADMIN en `badge-technical`, USER en `badge-hr`), Target Position (ou « — »), Sessions (nombre par utilisateur), Joined (ISO brut), Edit / Delete masqués pour soi-même ; confirmation « Permanently delete user {name}? This will not delete their sessions. ». Messages : `User "{name}" created successfully.`, « User updated successfully. », « User deleted successfully. », « Failed to create user: … », « You cannot delete your own account. ». |
| **Error** (`/error.xhtml`, 404/500) | — | Carte « Something went wrong » / « An error occurred while processing your request. », icône `bi-exclamation-triangle` ambre, bouton « Go Home » vers le login. |

### 3.3 Modèle de domaine et Firestore

Les dates sont stockées en **chaîne ISO-8601** (`Instant.now().toString()`). Les scores sont des `float` en Java, stockés en `double` dans Firestore. Les identifiants sont des UUID v4.

| Collection | Id doc | Champs (nom exact : type) | Notes de lecture |
|---|---|---|---|
| `users` | UUID | `name`, `email`, `passwordHash`, `role` (`USER`/`ADMIN`), `targetPosition`, `createdAt` : string | Rôle normalisé à la lecture : trim, majuscules, `USER` par défaut. Hash BCrypt (12 tours, `$2a$`) **ou** ancien SHA-256 hexadécimal (64 caractères) : à la connexion, un hash ancien est recalculé en BCrypt. |
| `sessions` | UUID | `userId`, `type` (TECHNICAL/HR/DOMAIN), `position`, `difficulty` (JUNIOR/MID/SENIOR), `status` (IN_PROGRESS/COMPLETED/ABANDONED), `questionCount` : long, `overallScore`, `relevanceAvg`, `clarityAvg`, `sentimentAvg` : double, `startedAt`, `endedAt`, `globalAssessment`, `readinessLevel` : string, `topStrengths`, `priorityImprovements`, `recommendedResources` : string[] | `findByUserId` filtre sur `userId` puis trie en mémoire par `startedAt` desc. `findAll` utilise `orderBy(startedAt desc)`. ABANDONED n'est jamais écrit par le code. |
| `sessions/{id}/questions` | UUID | `content`, `sessionId`, `category`, `aiDifficulty` : string, `order`, `estimatedDurationSeconds` : long, `expectedKeywords` : string[] | Valeurs par défaut à la lecture : `estimatedDurationSeconds` = 120, `expectedKeywords` = []. Tri par `order`. |
| `answers` | UUID | `sessionId`, `questionId`, `text`, `submittedAt` | Écrit uniquement par le parcours adaptatif. Le parcours classique (`/session/answer`) n'enregistre **pas** de réponse. |
| `feedback` | UUID | `sessionId`, `questionId`, `answerText`, `strengths`, `improvements`, `suggestedAnswer`, `shortComment`, `levelAssessment`, `positivePoints`, `improvementPoints`, `concreteAdvice`, `exampleAnswer`, `nextDifficulty` : string ; `relevanceScore`, `clarityScore`, `sentimentScore`, `overallScore`, `depthScore`, `vocabularyScore`, `examplesScore`, `globalScore` : double ; `keyStrengths`, `criticalGaps` : string[] | Valeurs par défaut à la lecture : chaînes vides `""` (sauf `nextDifficulty` = `"same"`), scores à 0. Lecture par `sessionId`, sans tri. |

**Échelles de score** (à respecter à la lettre) :
- Parcours adaptatif : les 5 critères sont notés de **0 à 100** (`depthScore`, `vocabularyScore`, `examplesScore`, `globalScore`). `relevanceScore` et `clarityScore` sont stockés en **/10** (valeur divisée par 10) ; `overallScore` = `globalScore / 10` ; `sentimentScore` = 0.
- Session : `overallScore`, `relevanceAvg` et `clarityAvg` sont des moyennes sur **/10**. `SessionSummaryDto.overallScore` = `session.overallScore × 10`, donc sur **/100**.
- Parcours classique : tous les scores sont sur /10, sentiment compris.

**Règles métier clés** (`SessionService`) :
- `startAdaptiveSession` : enregistre la session (IN_PROGRESS) puis génère la 1re question avec la difficulté `"intermediate"`, sans historique ; `order = 1`.
- `submitAdaptiveAnswer` :
  1. Vérifie la propriété de la session (sinon « Access denied to session: {id} »).
  2. **Idempotence** : si un feedback existe déjà pour `questionId`, on le renvoie. C'est la dernière question (`order >= questionCount`) ou la session est COMPLETED : on renvoie `nextQuestion = null` avec une synthèse reconstruite depuis la session. Sinon on renvoie la question `order + 1`.
  3. Session pas IN_PROGRESS : erreur « Session is not in progress: {id} ».
  4. Enregistre l'`Answer`.
  5. `analyzeAnswerDetailed` (séquentiel).
  6. Difficulté adaptative = moyenne des `globalScore` des feedbacks **précédents** (50 s'il n'y en a pas) : ≥ 75 donne `advanced`, ≥ 45 `intermediate`, sinon `beginner`.
  7. **En parallèle** : `generateDetailedFeedback` et, si ce n'est pas la dernière question, `generateAdaptiveQuestion` (questions déjà posées formatées `"{content} [category: {cat|General}]"`).
  8. Enregistre le feedback.
  9. Dernière question : `endSessionWithSummary`. Sinon : enregistre la question suivante (`order + 1`).
- `endSessionWithSummary` : construit les paires Q/R (`"(no answer)"` si la réponse manque, `globalScore` ou 0), appelle `generateSessionSummary`, recalcule les moyennes overall / relevance / clarity, passe la session en COMPLETED avec `endedAt`, écrit la synthèse sur la session et renvoie `summary.overallScore = session.overallScore × 10`.
- `forceEndSession` (`/end`) : vérifie la propriété et l'état IN_PROGRESS, puis appelle `endSessionWithSummary`.
- `submitAnswer` (classique) : `analyzeAnswer`, enregistre le feedback, cherche la question d'`order` supérieur ; s'il n'y en a pas, `completeSession` (moyennes relevance, clarity, sentiment et overall ; COMPLETED).
- `getSessionHistory` : pagination en mémoire (`subList`), `totalPages = ceil(total / size)`.
- `deleteSessionById` : supprime les feedbacks, puis les answers, puis les questions (lot), puis la session. `deleteUser` ne supprime **pas** les sessions.

### 3.4 Moteur d'IA

Interface `AIProvider`, implémentée par `ClaudeAIService` (`@Named("claude")`) et `OllamaAIService` (`@Named("ollama")`).

| Opération | Libellé métrique | Claude | Ollama |
|---|---|---|---|
| `generateQuestions(type, position, difficulty, count)` | `generate_questions` | Prompt sans system, renvoie un tableau JSON de chaînes | System JSON, `{ "questions": [...] }`, temp 0.75, éléments texte ou objet `{question}` |
| `analyzeAnswer(...)` | `analyze_answer` | Scores /10 et textes | temp 0.35, grille de notation stricte (« I don't know » < 2) |
| `generateAdaptiveQuestion(type, position, difficulty, asked)` | `adaptive_question` | `{question, difficulty, category, estimated_duration_seconds, expected_keywords}` | temp 0.75, « COMPLETELY DIFFERENT topic » |
| `analyzeAnswerDetailed(question, category, answer)` | `analyze_answer_detailed` | Pondération 25/20/25/15/15 | Pondération **30/20/25/10/15**, temp 0.35 |
| `generateDetailedFeedback(question, answer, category, analysis)` | `detailed_feedback` | `{positive_points, improvement_points, concrete_advice, example_answer, next_difficulty}` | temp 0.50 ; règle easier/same/harder |
| `generateSessionSummary(qaPairs)` | `session_summary` | `{overall_score, global_assessment, top_strengths, priority_improvements, recommended_resources, readiness_level}` | temp 0.45 ; règles de `readiness_level` |
| `pingApi()` | `ping` | `{"status":"ok"}` | temp 0.1 |
| `analyzeCv(text)` | `analyze_cv` | Texte tronqué à **12 000** caractères ; suppression des balises ``` ; **lève une exception** si le JSON est invalide | Texte tronqué à **4 000** ; temp 0.1 ; **repli** HR / « Professional » / MID avec un message |

- **Claude** : `POST https://api.anthropic.com/v1/messages`, en-têtes `x-api-key`, `anthropic-version: 2023-06-01`. Modèle `claude-sonnet-4-6`, `max_tokens` 1500, timeout de 30 s. Le prompt système JSON est ajouté quand il est fourni ; le texte est lu dans `content[0].text`.
- **Ollama** : `POST {OLLAMA_API_URL}/api/chat` avec `stream:false`, `format:"json"`, `options{temperature, num_predict:1500}`. Timeouts : connexion `OLLAMA_CONNECT_TIMEOUT_MS` (5000 par défaut), lecture `OLLAMA_READ_TIMEOUT_MS` (180000 par défaut). Post-traitement : suppression des balises ```json puis extraction du **premier objet JSON équilibré** (en tenant compte des chaînes et de l'échappement).
- **Replis** (à reproduire mot pour mot) :
  - Questions : « Tell me about yourself and your background. », « What are your main technical strengths? », « Describe a challenging project you worked on. », « How do you handle tight deadlines? », « Where do you see yourself in 5 years? ».
  - Question adaptative : « Tell me about a challenging project you worked on and how you overcame the difficulties. » (General, 180 s, mots-clés project / challenge / solution).
  - Analyse : scores à 5 (ou 50), level `mid`, « Answer received » / « Analysis unavailable ».
  - Feedback : « Answer received and evaluated. », « Detailed feedback unavailable. », « Continue practicing structured answers. », `nextDifficulty` `same`, `strengths` « Answer received. », `improvements` « Feedback generation failed. », `shortComment` « Keep practicing! ».
  - Synthèse : 50, « Session completed. Summary generation encountered an error. », [« Completed the interview session »], [« Continue practicing »], [], `almost_ready`.
- **Asymétrie des erreurs** : chez **Claude**, une erreur HTTP ou réseau **remonte** (`RuntimeException("Claude API call failed: …")`) et seule une erreur de parsing déclenche le repli. Chez **Ollama**, toute erreur, réseau comprise, est **interceptée** par chaque méthode, qui renvoie le repli. L'appel `callOllama` produit les messages « Ollama server is unreachable… » et « Ollama request timed out… ».
- **Choix du fournisseur** : l'en-tête HTTP `X-AI-Provider: claude|ollama` (envoyé par Android, `ollama` par défaut côté app) a priorité ; sinon la variable `AI_PROVIDER` (`ollama` par défaut) ; une valeur inconnue retombe sur `ollama`.
- **Pool d'exécution** : 8 threads dédiés aux appels d'IA en parallèle (feedback et question suivante, benchmark).
- **Benchmark admin** : `GET /api/benchmark/ai?operation=` exécute `generateQuestions(TECHNICAL, "Software Engineer", MID, 3)` sur les deux fournisseurs en parallèle et renvoie la latence et la réponse tronquée à 1000 caractères.

### 3.5 Sécurité

- JWT **JJWT 0.12** : clé `Keys.hmacShaKeyFor(Base64.decode(JWT_SECRET))`, l'algorithme HS256/384/512 dépend de la longueur de la clé. Claims : `sub` = email, `userId`, `role`, `iat`, `exp` = +24 h. `JWT_SECRET` est obligatoire (base64).
- Lecture du jeton : la plupart des contrôleurs REST acceptent le cookie `interview_jwt` **ou** `Authorization: Bearer` (le cookie d'abord). Les contrôleurs **Admin, Benchmark, Health et Metrics** ne lisent **que** l'en-tête.
- `/api/metrics` : Bearer égal au `METRICS_TOKEN` statique **ou** JWT ADMIN.
- Erreurs 500 : corps générique `{"error":"Internal server error"}`, journalisation détaillée côté serveur.
- Pas de CORS ni de CSRF (le JSF est servi depuis la même origine).

### 3.6 Observabilité

- Métriques Prometheus (noms à **conserver** : le dashboard Grafana `ai-performance.json` en dépend) :
  - `ai_request_duration_seconds` : histogramme, labels `provider`, `operation`, buckets 0.5, 1, 2, 5, 10, 20, 30, 60, 120.
  - `ai_requests_total` : compteur, labels `provider`, `operation`, `status` (`success`/`error`).
  - `ai_prompt_length_chars` : histogramme, labels `provider`, `operation`, buckets 100, 250, 500, 1000, 2000, 4000, 8000, 12000.
  - Métriques JVM `DefaultExports` (hotspot) : `jvm_memory_bytes_used`, `jvm_threads_current`, `jvm_threads_peak`… utilisées par 3 panneaux Grafana.
- Prometheus collecte `app:8080/interview-ai/api/metrics` toutes les 15 s, avec un `bearer_token_file`.
- Grafana 10.4.2 provisionné (datasource et dashboard), identifiants admin/interviewai.

### 3.7 Configuration (variables d'environnement)

| Variable | Défaut | Rôle |
|---|---|---|
| `AI_PROVIDER` | `ollama` (`claude` dans le compose) | Fournisseur par défaut |
| `ANTHROPIC_API_KEY` | — (obligatoire dans le compose) | Clé Claude ; lue à chaque appel |
| `OLLAMA_API_URL` | `http://localhost:11434` | |
| `OLLAMA_MODEL` | `mistral:7b` | |
| `OLLAMA_CONNECT_TIMEOUT_MS` / `OLLAMA_READ_TIMEOUT_MS` | 5000 / 180000 (10000 / 300000 dans le compose) | |
| `JWT_SECRET` | — (obligatoire) | Base64 |
| `METRICS_TOKEN` | — (obligatoire) | Bearer Prometheus |
| `FIREBASE_PROJECT_ID` | `interview-simulator-pfa` | |
| *(fichier)* `firebase-service-account.json` | classpath | Monté en lecture seule dans `WEB-INF/classes` |

### 3.8 Anomalies relevées (à traiter explicitement)

| # | Anomalie legacy | Traitement dans la migration |
|---|---|---|
| A1 | `POST /api/session/answer` ne vérifie **pas** que la session appartient à l'utilisateur et n'enregistre pas d'`Answer`. | Ajouter le contrôle de propriété (sans impact pour un client légitime). Ne pas enregistrer d'`Answer`, par parité. |
| A2 | Les résultats JSF (`ResultsBean`) ne contrôlent pas la propriété de la session. | Le web passe par `GET /api/history/{id}/details`, qui contrôle la propriété (les admins passent outre). |
| A3 | Dans `submitAdaptiveAnswer`, les tâches parallèles appellent `getProvider()` depuis un thread du pool, où le contexte de requête n'existe pas : l'en-tête `X-AI-Provider` est **ignoré** pour le feedback détaillé et la question suivante (repli sur `AI_PROVIDER`). | **Corriger** : le fournisseur est résolu **une seule fois** par requête puis passé au cas d'usage. |
| A4 | Android lit `Answer.answerText`, alors que le backend sérialise `text`. Les réponses apparaissent donc vides dans l'historique Android. | V1 : parité (`text`). Backlog : ajouter l'alias `answerText`, purement additif (§12). |
| A5 | Android lit `Feedback.comments` et `improvedAnswer`, absents du backend. | Même traitement que A4 (backlog). |
| A6 | Android déclare des endpoints inexistants (`/session/start`, `/session/{id}/results`, `/session/history`, `/feedback/{id}`), jamais appelés par ses ViewModels (code mort). | Ne pas les créer : un 404 est le comportement actuel. |
| A7 | `String.format("%.1f")` dépend de la locale de la JVM (« 7,5 » en `fr`). | Forcer `Locale.ROOT` / `Locale.US`, comme le comportement Docker actuel (`7.5`). |
| A8 | Le streak est calculé dans le fuseau du serveur. | Le web transmet son fuseau (`?tz=`) ; Europe/Paris si absent. |
| A9 | Graphique du dashboard : les sessions arrivent de la plus récente à la plus ancienne, donc la courbe est inversée dans le temps et « Last 5 » prend les 5 premiers points. | Écart assumé E5 : ordre chronologique, « Last N » = les N plus récentes. |
| A10 | `PUT /admin/users/{id}` sur un id inconnu renvoie 500. | Parité en V1 (500). Backlog : 404. |
| A11 | Admin, Benchmark et Health ignorent le cookie. | Le nouveau backend accepte cookie **et** en-tête partout (ajout, sans impact pour Android). |
| A12 | Les endpoints Admin renvoient **403** (et non 401) si le jeton est absent ou expiré, ce qui évite la déconnexion automatique côté Android. | **Parité stricte** (403), sinon le comportement de l'app Android change. |
| A13 | `analyzeCv` côté Claude lève une exception en cas d'échec de parsing (502), alors qu'Ollama renvoie un repli. | Parité. |
| A14 | Les feedbacks et answers sont renvoyés dans l'ordre Firestore (aléatoire, par id de document). | Parité côté API ; le web trie par `order` de question. |
| A15 | Une erreur d'IA dans une tâche parallèle du parcours adaptatif (feedback détaillé, question suivante) arrive enveloppée dans une `ExecutionException` et donne **500**, alors que la même erreur en séquentiel donne 503. | Corrigé : l'application déballe la `CompletionException`, donc **503** dans les deux cas (relevé en phase 2). |
| A16 | L'anneau du minuteur de session s'affiche comme un disque noir : `session.css` ne style ni `.timer-track` ni `.timer-progress` (remplissage SVG noir par défaut, trait de 1 unité invisible à 26 px). | Parité en V1 (même DOM, mêmes classes, relevé en phase 6 sur capture). Corrigé : écart assumé E11 (D-028). |

---

## 4. Contrat d'API à préserver (Android)

**URL de base** : `http://<hôte>:8080/interview-ai/api/` (Android : `http://10.0.2.2:8080/interview-ai/api/`).
**Authentification** : `Authorization: Bearer <jwt>`. Le nouveau backend accepte aussi le cookie `interview_jwt` (pour le web).
**En-tête optionnel** : `X-AI-Provider: claude|ollama`.
**Timeouts côté Android** : 30 s, et 120 s sur `/sessions/*/answer` et `/cv/analyze`. Le backend doit répondre dans ces délais avec Claude. Avec Ollama sur CPU, le dépassement de délai existe déjà aujourd'hui.
**Sérialisation** : JSON, **valeurs `null` incluses** (Jackson par défaut), enums sérialisés par leur **nom**, scores en `float` (et non `double`, pour éviter d'écrire `7.300000190734863`). Le web et Android tolèrent les champs supplémentaires.

> ⚠️ Un **401** déclenche la déconnexion côté Android (`UnauthorizedInterceptor`). Ne jamais renvoyer 401 là où le legacy renvoie autre chose.

### 4.1 Tableau des endpoints

| # | Méthode et chemin | Auth | Requête | Succès | Erreurs (statut → corps) | Utilisé par |
|---|---|---|---|---|---|---|
| 1 | `POST /auth/register` | — | `{name, email, password}` | **200** `AuthResponse` | 409 `{"error":"Email already registered"}` · 400 `{"error":"<msg>"}` · 500 `{"error":"Internal server error"}` | Android |
| 2 | `POST /auth/login` | — | `{email, password}` | **200** `AuthResponse` (+ `Set-Cookie` pour le web, voir ADR-07) | 401 `{"error":"Invalid credentials"}` · 500 | Android, web |
| 3 | `POST /auth/logout` | — | — | **200**, corps vide (+ suppression du cookie) | — | Android, web |
| 4 | `GET /profile` | JWT | — | **200** `{name, email, targetPosition, role}` (+ `id` ajouté pour le web) | 401 `{"error":"Unauthorized"}` · 404 `{"error":"User not found"}` · 500 `{"error":"Internal error"}` | web (nouveau) |
| 5 | `PUT /profile` | JWT | `{name, targetPosition}` | **200** `{"message":"Profil mis à jour"}` | 400 `{"error":"Le nom est requis"}` / `{"error":"Nom trop long (max 100 caractères)"}` · 401 `{"error":"Unauthorized"}` · 404 · 500 `{"error":"Internal error"}` | Android, web |
| 6 | `POST /sessions/start` | JWT | `{type, position, difficulty, questionCount}` | **200** `{sessionId, firstQuestion: Question}` | 401 (vide) · 400 `{"error":"type is required"}` / `"position is required"` / `"questionCount must be between 1 and 20"` / message de `valueOf` d'enum invalide · 503 `{"error":"AI service unavailable: <msg>"}` · 500 | Android, web |
| 7 | `POST /sessions/{id}/answer` | JWT | `{questionId, answerText}` | **200** `AnswerFeedbackResponse` | 401 (vide) · 400 `"questionId is required"` / `"answerText is required"` / `"Access denied to session: {id}"` (**400**, pas 403) / `"Session is not in progress: {id}"` · 404 `"Session not found: {id}"` / `"Question not found: {id}"` · 503 · 500 | Android, web |
| 8 | `GET /sessions/{id}` | JWT | — | **200** `SessionStateDto` | 401 · 404 · 403 `"Access denied…"` · 500 | Android, web |
| 9 | `POST /sessions/{id}/end` | JWT | — | **200** `SessionSummaryDto` | 401 · 404 · 403 · 400 `"Session is not in progress…"` · 503 · 500 | Android |
| 10 | `POST /session/answer` | JWT | `{sessionId, questionId, answerText}` | **200** `{feedback, nextQuestion}` | 401 (vide) · 500 pour **toute** autre erreur | Ancien web (conservé pour parité) |
| 11 | `GET /history?page=0&size=10` | JWT | — | **200** `HistoryPageDto` | 401 · 500. `size` hors de [1, 100] ramené à 10 ; `page` < 0 ramené à 0 | Android, web |
| 12 | `GET /history/{id}/details` | JWT | — | **200** `HistoryDetailsDto` (un ADMIN voit toutes les sessions) | 401 · 404 · 403 · 500 | Android, web |
| 13 | `POST /cv/analyze` | JWT | multipart, champ **`file`** | **200** `{type, position, difficulty, reasoning}` | 401 `{"error":"Authentication required"}` · 400 `"No file uploaded"` / `"Only PDF files are accepted"` (selon le **nom** du fichier) / `"File too large. Maximum allowed size is 5 MB"` / `"Could not extract text from PDF. Ensure the file is not a scanned image"` / `"PDF contains no extractable text. Scanned image PDFs are not supported"` (moins de 100 caractères) · 500 `"Could not read uploaded file"` · 503 `"AI service temporarily unavailable"` · 502 `"CV analysis could not produce a recommendation"` | Android, web |
| 14 | `GET /health/ai` | JWT | — | **200** `HealthStatusDto` (status `ok`) | 401 (vide) · 503 `HealthStatusDto` (status `unreachable`, message selon le fournisseur) | Android |
| 15 | `GET /admin/dashboard` | ADMIN | — | **200** `AdminDashboardDto` | **403** (vide) si pas ADMIN, jeton absent ou invalide · 500 | Android, web |
| 16 | `GET /admin/users` | ADMIN | — | **200** `UserAdminDto[]` | 403 · 500 | Android, web |
| 17 | `POST /admin/users` | ADMIN | `{name, email, password, role, targetPosition}` | **201** `UserAdminDto` | 403 · 409 `{"error":"Email already registered"}` · 500 | Android, web |
| 18 | `PUT /admin/users/{id}` | ADMIN | `{name, email, targetPosition, role}` | **200** (vide) | 403 · 500 (y compris pour un id inconnu) | Android, web |
| 19 | `DELETE /admin/users/{id}` | ADMIN | — | **204** | 403 · 400 `{"error":"Cannot delete yourself"}` · 500 | Android, web |
| 20 | `POST /admin/users/{id}/promote` | ADMIN | — | **200** (vide) | 403 · 500 | Android |
| 21 | `POST /admin/users/{id}/demote` | ADMIN | — | **200** (vide) | 403 · 400 `{"error":"Cannot demote yourself"}` · 500 | Android |
| 22 | `DELETE /admin/sessions/{id}` | ADMIN | — | **204** | 403 · 500 | Android, web |
| 23 | `GET /benchmark/ai?operation=` | ADMIN | — | **200** `BenchmarkResultDto` | 403 `{"error":"ADMIN role required"}` | Outillage |
| 24 | `GET /metrics` | `METRICS_TOKEN` ou JWT ADMIN | — | **200** `text/plain; version=0.0.4` | 401 (vide) | Prometheus |

**Endpoints ajoutés (web uniquement, purement additifs, ignorés par Android)** :

| # | Méthode et chemin | Réponse |
|---|---|---|
| W1 | `GET /dashboard?tz=Europe/Paris` | `{totalSessions, averageScore, averageScoreFormatted, bestType, streakDays, recentSessions: InterviewSession[≤5], chart: {labels[], scores[]}}` |
| W2 | `GET /progress` | `{labels[], scores[]}` (sessions COMPLETED, ordre chronologique) |

### 4.2 Schémas JSON exacts

```jsonc
// AuthResponse
{ "token": "…", "userId": "uuid", "name": "Aiman", "role": "USER" }

// Question  (null possible sur category / aiDifficulty pour le parcours classique)
{ "id": "uuid", "sessionId": "uuid", "content": "…", "order": 1,
  "category": "System Design", "aiDifficulty": "intermediate",
  "estimatedDurationSeconds": 120, "expectedKeywords": ["…"] }

// Answer
{ "id": "uuid", "sessionId": "uuid", "questionId": "uuid", "text": "…", "submittedAt": "2026-12-06T10:15:30.123Z" }

// Feedback  (les champs formatted* viennent des getters Lombok et DOIVENT être présents)
{ "id": "uuid", "sessionId": "uuid", "questionId": "uuid", "answerText": "…",
  "relevanceScore": 7.5, "clarityScore": 6.0, "sentimentScore": 0.0, "overallScore": 7.0,
  "strengths": "…", "improvements": "…", "suggestedAnswer": "…", "shortComment": "…",
  "depthScore": 70.0, "vocabularyScore": 65.0, "examplesScore": 60.0, "globalScore": 70.0,
  "levelAssessment": "mid", "keyStrengths": ["…"], "criticalGaps": ["…"],
  "positivePoints": "…", "improvementPoints": "…", "concreteAdvice": "…",
  "exampleAnswer": "…", "nextDifficulty": "same",
  "formattedOverallScore": "7.0", "formattedRelevanceScore": "7.5",
  "formattedClarityScore": "6.0", "formattedSentimentScore": "0.0" }

// InterviewSession
{ "id": "uuid", "userId": "uuid", "type": "TECHNICAL", "position": "…", "difficulty": "MID",
  "status": "IN_PROGRESS", "questionCount": 10, "overallScore": 0.0, "relevanceAvg": 0.0,
  "clarityAvg": 0.0, "sentimentAvg": 0.0, "startedAt": "…", "endedAt": null,
  "globalAssessment": null, "topStrengths": [], "priorityImprovements": [],
  "recommendedResources": [], "readinessLevel": null,
  "formattedOverallScore": "0.0", "formattedRelevanceAvg": "0.0",
  "formattedClarityAvg": "0.0", "formattedSentimentAvg": "0.0" }

// SessionSummaryDto  (overallScore sur 100)
{ "overallScore": 72.0, "globalAssessment": "…", "topStrengths": [], "priorityImprovements": [],
  "recommendedResources": [], "readinessLevel": "almost_ready" }

// StartSessionResponse        { "sessionId": "uuid", "firstQuestion": Question }
// AnswerFeedbackResponse      { "feedback": Feedback, "nextQuestion": Question|null, "sessionSummary": SessionSummaryDto|null }
// AnswerResponse (classique)  { "feedback": Feedback, "nextQuestion": Question|null }
// SessionStateDto             { "session", "questions", "answers", "feedbacks", "totalQuestions", "answeredCount" }
//                             totalQuestions = session.questionCount ; answeredCount = feedbacks.length
// HistoryPageDto              { "page", "size", "totalElements", "totalPages", "sessions": InterviewSession[] }
// HistoryDetailsDto           { "session", "questions", "answers", "feedbacks" }
// CvAnalysisResponse          { "type", "position", "difficulty", "reasoning" }
// HealthStatusDto             { "provider", "status": "ok|unreachable", "message", "latencyMs", "model", "url": string|null }
// AdminDashboardDto           { "totalUsers", "completedCount", "inProgressCount", "platformAvgScore",
//                               "sessions": [{ "id","userId","position","type","difficulty","overallScore","status","startedAt" }] }
//                             platformAvgScore = moyenne des overallScore > 0 des sessions COMPLETED
// UserAdminDto                { "id","name","email","role","targetPosition","createdAt" }
// BenchmarkResultDto          { "operation", "prompt", "claude": ProviderResult, "ollama": ProviderResult }
//   ProviderResult            { "provider","latencyMs","response","status":"success|error","error" }
```

### 4.3 Comportements implicites à conserver

- Une réponse `200` sans corps (promote, demote, PUT admin user, logout) doit garder un `Content-Length: 0`, sans `{}`.
- Les dates sont des chaînes ISO produites par `Instant.toString()`, jamais des tableaux ni des timestamps numériques.
- `GET /history` sans paramètres équivaut à `page=0` et `size=10`.
- La taille maximale d'upload côté serveur doit être **supérieure** à 5 Mo (10 Mo par exemple). Sinon Spring renvoie un 413 au lieu du 400 métier « File too large… ».
- Les requêtes d'IA peuvent durer plusieurs minutes avec Ollama : aucun timeout de requête côté serveur ne doit être inférieur à `OLLAMA_READ_TIMEOUT_MS`.

---

## 5. Décisions d'architecture (ADR)

| ADR | Décision | Justification |
|---|---|---|
| **ADR-01** | **Java 21**, **Spring Boot** dernière version stable (3.5.x ou 4.x, à figer en phase 0 selon la compatibilité de firebase-admin et springdoc), **Maven multi-module**. | LTS ; lisible sur un CV ; le découpage en modules impose les frontières de l'hexagone à la compilation. |
| **ADR-02** | **Architecture hexagonale** : `domain` (Java pur) ← `application` (cas d'usage et ports, Java pur) ← adaptateurs (`rest`, `firestore`, `ai`, `security`, `pdf`) ← `bootstrap` (Spring Boot, câblage). | Domaine testable sans infrastructure ; fournisseurs d'IA et persistance interchangeables. |
| **ADR-03** | On **garde Firestore** (firebase-admin) comme base, avec le même schéma. | Données existantes, Android et legacy partagent la base ; une migration de SGBD sort du périmètre. L'adaptateur est isolé : un futur adaptateur PostgreSQL serait possible (backlog). |
| **ADR-04** | **JWT via JJWT 0.12**, même secret, mêmes claims, même expiration ; **BCrypt via `spring-security-crypto`** (compatible avec les hash `$2a$` de jBCrypt) ; on garde la mise à niveau des anciens hash SHA-256. | Exigence P3. |
| **ADR-05** | **Spring Security** sans état, avec un `JwtAuthenticationFilter` (Bearer prioritaire, puis cookie) et un **`LegacyAuthErrorResponder`** qui reproduit par chemin les corps et statuts 401/403 du legacy (tableau §4.1). | Exigence P1 (codes d'erreur Android). |
| **ADR-06** | **Le choix du fournisseur d'IA est une donnée d'entrée du cas d'usage** (`AiProviderName`), résolue dans l'adaptateur REST à partir de `X-AI-Provider` ou de la config. Côté sortie, un `AiProviderRegistry` donne l'implémentation. | Corrige A3, reste explicite et testable, supprime le bean à portée requête. |
| **ADR-07** | **Authentification web par cookie HttpOnly** `interview_jwt` posé par `POST /auth/login` (Path=`/interview-ai`, SameSite=`Strict`, `Secure` configurable, Max-Age 86400) ; supprimé par `/auth/logout`. Le web n'accède **jamais** au jeton. L'utilisateur courant est lu via `GET /api/profile`. `register` ne pose pas de cookie (parité : redirection vers le login). Android, qui n'a pas de gestionnaire de cookies, n'est pas concerné. | Pas de JWT en `localStorage` (risque XSS) ; même mécanisme que le JSF. |
| **ADR-08** | **Protection CSRF** : SameSite=Strict, plus l'en-tête `X-Requested-With: XMLHttpRequest` **exigé** sur les requêtes mutantes authentifiées par **cookie** (pas par Bearer). | Défense en profondeur sans jeton CSRF ; aucun impact pour Android. |
| **ADR-09** | **Même origine pour le web** : nginx sert la SPA et relaie `/interview-ai/api/*` vers le backend ; en dev, c'est le proxy Vite. Pas de CORS. | Le cookie fonctionne naturellement ; configuration simple. |
| **ADR-10** | **Micrometer + registre Prometheus**, en **gardant les noms** des métriques d'IA (`ai_request_duration_seconds` avec buckets explicites, `ai_requests_total`, `ai_prompt_length_chars`) ; exposition via un **contrôleur dédié** `GET /api/metrics` (contrôle du jeton) qui délègue à `PrometheusMeterRegistry.scrape()`. Actuator `health` exposé séparément sur `/interview-ai/actuator/health`. Les panneaux JVM du dashboard Grafana sont adaptés aux noms Micrometer (`jvm_memory_used_bytes`, `jvm_threads_live_threads`, `jvm_threads_peak_threads`). | Évite le conflit entre `/api/health/ai` et l'actuator ; garde le dashboard Grafana. |
| **ADR-11** | **Web** : React (dernière stable) + TypeScript `strict` + Vite ; React Router ; TanStack Query pour les données serveur ; **CSS vanilla global** qui reprend les feuilles du legacy, avec les **mêmes noms de classes** ; **aucune dépendance CSS** (Bootstrap remplacé par `utilities.css`, réimplémentation exacte des seules classes utilisées). Icônes : `bootstrap-icons`, police d'icônes auto-hébergée (pas un framework CSS). Polices : `@fontsource` (Outfit, DM Sans, JetBrains Mono). Graphiques : `chart.js` derrière un petit composant React. | Fidélité visuelle maximale, stack moderne, exigence « CSS vanilla » respectée. |
| **ADR-12** | **Le web suit le parcours adaptatif** (`/sessions/*`), comme Android. L'endpoint classique `/session/answer` reste servi, par parité, mais n'est plus utilisé par le web. | Feedback plus riche, une seule logique de session ; écart assumé E1. |
| **ADR-13** | **Contrat REST découplé du domaine** : DTO `record` dans l'adaptateur REST qui reproduisent **exactement** le JSON du legacy (y compris les champs `formatted*`), avec un mapping explicite depuis le domaine. | Le domaine peut évoluer sans casser Android (couche anticorruption). |
| **ADR-14** | **Pas de Lombok** dans `domain` et `application` (records Java 21). Lombok n'est pas recommandé non plus dans les adaptateurs. | Code explicite, moins de magie, meilleure lisibilité pour un relecteur. |
| **ADR-15** | **Documentation OpenAPI** (springdoc) générée et versionnée dans `backend/docs/openapi.yaml` ; elle sert de source au client TypeScript (`openapi-typescript`, types seulement). | Contrat typé de bout en bout. |

---

## 6. Architecture cible : backend Spring Boot hexagonal

### 6.1 Modules Maven

```
backend/
├── pom.xml                              # parent : versions, dependencyManagement, plugins (surefire, failsafe, jacoco, spotless)
├── interview-domain/                    # Java pur, AUCUNE dépendance externe (sauf tests)
├── interview-application/               # dépend de domain ; Java pur
├── interview-adapter-rest/              # Spring Web MVC, Security, Validation → application
├── interview-adapter-firestore/         # firebase-admin → application
├── interview-adapter-ai/                # java.net.http + Jackson + Micrometer → application
├── interview-adapter-security/          # JJWT + spring-security-crypto → application
├── interview-adapter-pdf/               # PDFBox 3 → application
├── interview-bootstrap/                 # @SpringBootApplication, config, câblage des beans, Actuator ; dépend de tout
└── docs/                                # openapi.yaml, schémas d'architecture
```

Racine des packages : `com.pfa.interviewai` (identique au legacy, pour simplifier les comparaisons).

**Règles ArchUnit** (module `interview-bootstrap`, tests) :
- `..domain..` ne dépend que de `java..`.
- `..application..` ne dépend que de `..domain..` et `java..`.
- Les adaptateurs ne dépendent pas les uns des autres.
- Aucune classe `@RestController` hors de `..adapter.in.rest..`.
- Aucune référence à `com.google.cloud`, `org.apache.pdfbox`, `io.jsonwebtoken` ou `org.springframework` dans `domain` et `application`.

### 6.2 Domaine (`interview-domain`)

```
com.pfa.interviewai.domain
├── model/
│   ├── user/          User (id, name, email, passwordHash, role, targetPosition, createdAt), Role {USER, ADMIN}
│   ├── session/       InterviewSession, SessionStatus, InterviewType(label, icon), Difficulty(label, description),
│   │                  SessionSummary, ReadinessLevel? (on garde String pour la parité)
│   ├── question/      Question
│   ├── answer/        Answer
│   ├── feedback/      Feedback (tous les champs de §3.3)
│   ├── cv/            CvRecommendation (type, position, difficulty, reasoning)
│   └── ai/            AiProviderName {CLAUDE, OLLAMA} (+ parse tolérant, repli OLLAMA), AdaptiveLevel {BEGINNER, INTERMEDIATE, ADVANCED}
├── policy/
│   ├── AdaptiveDifficultyPolicy      # moyenne des globalScore précédents (50 par défaut) → ≥75 advanced, ≥45 intermediate, sinon beginner
│   ├── SessionScoring                # moyennes (classique : 4 moyennes ; adaptatif : overall, relevance, clarity)
│   ├── UserDashboardCalculator       # total, moyenne (toutes sessions), type le plus fréquent, streak (ZoneId en paramètre)
│   └── ScoreFormat                   # "%.1f" en Locale.ROOT
└── exception/                        # messages identiques au legacy (cf. §4.1)
    ├── SessionNotFoundException("Session not found: {id}")
    ├── QuestionNotFoundException("Question not found: {id}" | "Question not found")
    ├── SessionAccessDeniedException("Access denied to session: {id}")
    ├── SessionNotInProgressException("Session is not in progress: {id}")
    ├── EmailAlreadyRegisteredException("Email already registered")
    ├── InvalidCredentialsException("Invalid credentials")
    ├── PasswordsDoNotMatchException("Passwords do not match")
    ├── UserNotFoundException("User not found: {id}")
    ├── SelfActionForbiddenException("Cannot delete yourself" | "Cannot demote yourself")
    └── AiUnavailableException(provider, cause)   # erreurs réseau, timeout, HTTP ≠ 200
```

### 6.3 Application (`interview-application`)

**Ports entrants** (`port.in`, une interface par cas d'usage, commandes et vues en `record`) :

| Cas d'usage | Entrée | Sortie | Endpoint |
|---|---|---|---|
| `RegisterUserUseCase` | `RegisterCommand(name, email, password)` | `AuthResult(token, userId, name, role)` | 1 |
| `LoginUseCase` | `LoginCommand(email, password)` | `AuthResult` | 2 |
| `GetProfileUseCase` | `userId` | `ProfileView` | 4 |
| `UpdateProfileUseCase` | `UpdateProfileCommand(userId, name, targetPosition)` | — | 5 |
| `StartAdaptiveSessionUseCase` | `StartSessionCommand(userId, type, position, difficulty, questionCount, provider)` | `StartedSession(sessionId, firstQuestion)` | 6 |
| `SubmitAdaptiveAnswerUseCase` | `SubmitAnswerCommand(userId, sessionId, questionId, answerText, provider)` | `AnswerOutcome(feedback, nextQuestion?, summary?)` | 7 |
| `GetSessionStateUseCase` | `userId, sessionId` | `SessionStateView` | 8 |
| `EndSessionUseCase` | `userId, sessionId, provider` | `SessionSummary` | 9 |
| `SubmitClassicAnswerUseCase` | `userId, sessionId, questionId, answerText, provider` | `ClassicAnswerOutcome` | 10 |
| `GetHistoryPageUseCase` | `userId, page, size` | `HistoryPage` | 11 |
| `GetSessionDetailsUseCase` | `requester(userId, role), sessionId` | `SessionDetailsView` | 12 |
| `AnalyzeCvUseCase` | `CvFile(filename, bytes), provider` | `CvRecommendation` | 13 |
| `CheckAiHealthUseCase` | `provider` | `AiHealth` | 14 |
| `GetAdminDashboardUseCase` | — | `AdminDashboardView` | 15 |
| `ManageUsersUseCase` (list, create, update, delete, promote, demote) | … | … | 16–21 |
| `DeleteSessionUseCase` | `sessionId` | — | 22 |
| `BenchmarkAiProvidersUseCase` | `operation` | `BenchmarkResult` | 23 |
| `GetUserDashboardUseCase` | `userId, zoneId` | `UserDashboardView` | W1 |
| `GetProgressUseCase` | `userId` | `ProgressView` | W2 |

Les validations d'entrée qui produisent les messages 400 (type et position requis, `questionCount` entre 1 et 20, `questionId` et `answerText` requis, nom requis et au plus 100 caractères) se font **dans l'adaptateur REST**, avec les messages exacts, pour coller au legacy. Les invariants métier (propriété, état de la session) relèvent de l'application et du domaine.

**Ports sortants** (`port.out`) :

| Port | Méthodes | Adaptateur |
|---|---|---|
| `UserRepository` | `save`, `findById`, `findByEmail`, `existsByEmail`, `findAll`, `update`, `delete` | firestore |
| `SessionRepository` | `save`, `update`, `findById`, `findByUserId` (trié desc), `findAll` (trié desc), `delete` (+ questions) | firestore |
| `QuestionRepository` | `save(sessionId, q)`, `findAllBySession` (trié par `order`), `findNext(sessionId, order)` | firestore (sous-collection) |
| `AnswerRepository` | `save`, `findBySession`, `deleteBySession` | firestore |
| `FeedbackRepository` | `save`, `findBySession`, `deleteBySession` | firestore |
| `AiProvider` | les 8 opérations de §3.4 | ai (claude, ollama) |
| `AiProviderRegistry` | `get(AiProviderName)`, `defaultProvider()`, `describe(name)` → (model, url) | ai |
| `PasswordHasher` | `hash`, `matches`, `isLegacy` | security |
| `AccessTokenIssuer` | `issue(email, userId, role)` | security |
| `AccessTokenVerifier` | `verify(token)` → `AuthenticatedUser(userId, email, role)` | security (utilisé par le filtre REST) |
| `CvTextExtractor` | `extract(bytes)` → texte (exception si échec) | pdf |
| `Clock` / `IdGenerator` | `now()` (format ISO via `Instant.toString()`) / `newId()` (UUID) | bootstrap |

**Concurrence** : `SubmitAdaptiveAnswerService` reçoit un `java.util.concurrent.Executor` injecté (pool borné à 8 threads, nommé `ai-task-`). Le feedback détaillé et la question suivante sont lancés en parallèle avec `CompletableFuture`, **sur le même `AiProvider`**, résolu une seule fois (ADR-06).

### 6.4 Adaptateur REST (`interview-adapter-rest`)

```
com.pfa.interviewai.adapter.in.rest
├── controller/   AuthController, ProfileController, AdaptiveSessionController (/sessions), ClassicSessionController (/session),
│                 HistoryController, CvController, HealthController, AdminController, BenchmarkController,
│                 MetricsController, WebDashboardController (/dashboard, /progress)
├── dto/          records qui reproduisent §4.2 (QuestionJson, FeedbackJson avec formatted*, InterviewSessionJson…)
├── mapper/       domain → dto (méthodes statiques ou composants dédiés)
├── security/     SecurityConfig (stateless, règles par chemin), JwtAuthenticationFilter (Bearer, puis cookie),
│                 LegacyAuthErrorResponder (entry point et access-denied par chemin), CookieFactory,
│                 CsrfHeaderFilter (ADR-08), CurrentUser (@AuthenticationPrincipal)
├── ai/           AiProviderResolver (en-tête X-AI-Provider, puis config ; repli ollama)
└── error/        RestExceptionHandler (@RestControllerAdvice) : exception → statut et {"error": msg}
```

**Table de correspondance des erreurs** (reproduit les `catch` du legacy, contrôleur par contrôleur) :

| Exception | /sessions/start | /sessions/{id}/answer | /sessions/{id} GET, /end, /history/{id}/details | /session/answer | autres |
|---|---|---|---|---|---|
| `SessionNotFound`, `QuestionNotFound` | 400 | **404** | **404** | 500 | — |
| `SessionAccessDenied` | 400 | **400** | **403** | 500 | — |
| `SessionNotInProgress` | 400 | 400 | 400 | 500 | — |
| `AiUnavailable` | **503** `AI service unavailable: <msg>` | 503 | 503 (/end) | 500 | cv : 503 `AI service temporarily unavailable` |
| `IllegalArgument` (enum invalide) | 400 `<msg>` | — | — | — | — |
| `EmailAlreadyRegistered` | — | — | — | — | 409 |
| `InvalidCredentials` | — | — | — | — | 401 |
| Autre | 500 `{"error":"Internal server error"}` | idem | idem | idem | profil : 500 `{"error":"Internal error"}` |

> Le message d'`AiUnavailable` doit reprendre le texte d'origine (« Claude API call failed: … », « Ollama server is unreachable… ») parce que le corps 503 l'inclut. À vérifier dans les tests de contrat, sans comparer le détail variable.

**Sécurité, règles par chemin** :
- `permitAll` : `/api/auth/**`, `/actuator/health`.
- `authenticated` : `/api/profile`, `/api/sessions/**`, `/api/session/**`, `/api/history/**`, `/api/cv/**`, `/api/health/**`, `/api/dashboard`, `/api/progress`.
- `hasRole(ADMIN)` : `/api/admin/**`, `/api/benchmark/**`.
- `/api/metrics` : contrôle manuel dans le contrôleur (token statique ou JWT ADMIN).
- `LegacyAuthErrorResponder` : `/api/profile` → 401 `{"error":"Unauthorized"}` ; `/api/cv/**` → 401 `{"error":"Authentication required"}` ; `/api/admin/**` → **403 vide** (y compris sans jeton) ; `/api/benchmark/**` → 403 `{"error":"ADMIN role required"}` ; le reste → 401 vide.

### 6.5 Adaptateur Firestore (`interview-adapter-firestore`)

- `FirestoreConfig` : `GoogleCredentials` depuis `interview.firebase.credentials-path` (`file:` ou `classpath:`, défaut `classpath:firebase-service-account.json`) et `projectId`. Prise en charge de `FIRESTORE_EMULATOR_HOST` pour les tests.
- Un mapper par collection, avec **exactement** les noms de champs et les valeurs par défaut de §3.3 (lecture tolérante : `getDouble` null → 0, listes absentes → `[]`, rôle normalisé…).
- Appels bloquants (`ApiFuture.get()`), comme le legacy ; on peut ajouter un timeout raisonnable.
- Suppressions en lot (`WriteBatch`) : questions, feedbacks, answers.
- Index : aucun index composite n'est nécessaire (requêtes de §3.3). Les vérifier sur l'émulateur.

### 6.6 Adaptateur IA (`interview-adapter-ai`)

```
com.pfa.interviewai.adapter.out.ai
├── AiProviderRegistryImpl
├── claude/   ClaudeAiProvider, ClaudeClient (HttpClient), ClaudeProperties (apiKey résolue à l'appel, model, maxTokens, timeout, url, version)
├── ollama/   OllamaAiProvider, OllamaClient, OllamaProperties (url, model, timeouts), Temperatures
├── prompt/   ClaudePrompts, OllamaPrompts       # textes COPIÉS À L'IDENTIQUE du legacy (blocs de texte), y compris les %% et la casse
├── parsing/  JsonExtraction (sanitize + extraction du premier objet équilibré), stripCodeFences, ResponseParsers
├── fallback/ Fallbacks                         # toutes les valeurs de repli de §3.4
└── metrics/  AiMetrics (Micrometer : Timer avec SLO = buckets legacy, Counter, DistributionSummary)
```

- Reproduire l'**asymétrie des erreurs** (Claude propage, Ollama absorbe) et les messages d'exception.
- `ping` : Claude et Ollama, mêmes prompts.
- Pas de SDK Anthropic en V1 (parité des requêtes HTTP). Le passage au SDK officiel et à un modèle plus récent est au backlog.

### 6.7 Adaptateurs Security et PDF

- `JjwtAccessTokenService` implémente `AccessTokenIssuer` et `AccessTokenVerifier` (claims de §3.5). `JWT_SECRET` est validé au démarrage (base64 valide, au moins 256 bits) : **échec rapide** avec le message du legacy.
- `BcryptPasswordHasher` : `BCryptPasswordEncoder(12)` pour hasher, `matches` qui gère aussi l'ancien SHA-256 hexadécimal.
- `PdfBoxCvTextExtractor` : `Loader.loadPDF(bytes)`, puis `PDFTextStripper`, puis `strip()`.

### 6.8 Bootstrap et configuration

`application.yml` (correspondance avec les variables d'environnement du legacy) :

```yaml
server:
  port: 8080
  servlet.context-path: /interview-ai
  tomcat.connection-timeout: 5m
spring:
  servlet.multipart: { max-file-size: 10MB, max-request-size: 10MB }
  jackson:
    default-property-inclusion: always
    serialization.write-dates-as-timestamps: false
  mvc.async.request-timeout: -1
interview:
  ai:
    default-provider: ${AI_PROVIDER:ollama}
    executor-pool-size: 8
    claude: { api-key: ${ANTHROPIC_API_KEY:}, model: ${CLAUDE_MODEL:claude-sonnet-4-6}, max-tokens: 1500, timeout: 30s,
              url: https://api.anthropic.com/v1/messages, version: 2023-06-01 }
    ollama: { url: ${OLLAMA_API_URL:http://localhost:11434}, model: ${OLLAMA_MODEL:mistral:7b},
              connect-timeout-ms: ${OLLAMA_CONNECT_TIMEOUT_MS:5000}, read-timeout-ms: ${OLLAMA_READ_TIMEOUT_MS:180000} }
  security:
    jwt: { secret: ${JWT_SECRET}, expiration: 24h }
    metrics-token: ${METRICS_TOKEN}
    cookie: { name: interview_jwt, path: /interview-ai, same-site: Strict, secure: ${COOKIE_SECURE:false}, max-age: 86400 }
  firebase:
    project-id: ${FIREBASE_PROJECT_ID:interview-simulator-pfa}
    credentials-path: ${FIREBASE_CREDENTIALS_PATH:classpath:firebase-service-account.json}
management:
  endpoints.web: { base-path: /actuator, exposure.include: health }
  endpoint.health.show-details: never
  metrics.distribution:   # buckets fixés dans AiMetrics, par code
```

- Classes `@ConfigurationProperties` validées (`@Validated`), dans le module bootstrap ou adaptateur concerné.
- `UseCaseConfig` : déclare les services applicatifs en `@Bean`, sans annotation Spring dans le module application.
- Journalisation : SLF4J, format JSON optionnel en prod ; ne **jamais** journaliser de prompt complet en `INFO` (le legacy journalise la réponse brute d'Ollama sur 500 caractères : on la passe en `DEBUG`).

---

## 7. Architecture cible : web React + TypeScript + CSS vanilla

### 7.1 Stack et outillage

- Vite, React, TypeScript (`strict`, `noUncheckedIndexedAccess`), React Router, TanStack Query, `chart.js`, `bootstrap-icons` (police), `@fontsource/outfit`, `@fontsource/dm-sans`, `@fontsource/jetbrains-mono`.
- Qualité : ESLint (typescript-eslint, react-hooks, jsx-a11y), Prettier, `tsc --noEmit` en CI.
- Tests : Vitest, React Testing Library, MSW (mocks d'API), Playwright (E2E et captures comparées).
- Types d'API : générés depuis `backend/docs/openapi.yaml` par `openapi-typescript` (types seulement), avec un client `fetch` maison.

### 7.2 Arborescence

```
web/
├── index.html
├── vite.config.ts            # proxy /interview-ai/api → http://localhost:8080
├── public/                   # favicon
└── src/
    ├── main.tsx, App.tsx, router.tsx
    ├── assets/               # logo-wordmark.png, logo-mark.png (copiés de legacy/src/main/webapp/resources/images)
    ├── styles/
    │   ├── tokens.css        # :root (copie exacte des variables de main.css)
    │   ├── reboot.css        # sous-ensemble du « reboot » Bootstrap 5.3 dont dépend le rendu (titres, marges, box-sizing…)
    │   ├── utilities.css     # réimplémentation EXACTE des classes Bootstrap utilisées (voir §7.6)
    │   ├── main.css          # copie de legacy main.css (layout, sidebar, cartes, tableaux, formulaires, setup…)
    │   ├── auth.css          # copie de legacy auth.css
    │   ├── session.css       # copie de legacy session.css
    │   └── index.css         # @import dans l'ordre : fonts, icons, tokens, reboot, utilities, main, auth, session
    ├── api/
    │   ├── client.ts         # fetch : base '/interview-ai/api', credentials 'include', X-Requested-With, X-AI-Provider, erreurs typées
    │   ├── types.ts          # généré depuis OpenAPI, ou écrit à la main d'après §4.2 au départ
    │   └── endpoints/        # auth.ts, profile.ts, sessions.ts, history.ts, cv.ts, admin.ts, dashboard.ts
    ├── auth/                 # AuthProvider (useQuery /profile), RequireAuth, RequireAdmin, useCurrentUser
    ├── components/
    │   ├── layout/           # AppLayout, Sidebar, Topbar, AuthLayout (fond, carte glass, faisceaux, pied de page)
    │   ├── ui/               # Icon, Button, Badge, ScoreBadge, MiniBar, CriteriaBar, StatRow, EmptyState, Alert, PillTabs, ScoreRing, Spinner
    │   └── charts/           # LineChart, BarChart (wrappers chart.js : création/destruction dans useEffect)
    ├── features/
    │   ├── auth/             # LoginPage, RegisterPage, PasswordField
    │   ├── dashboard/        # DashboardPage, QuickStart, RecentSessionsTable, ProgressCard
    │   ├── setup/            # SetupPage, Gateway, CvUpload, steps/TypeStep…LaunchStep, useSetupWizard (useReducer)
    │   ├── session/          # SessionPage, SessionHeader, Timer, QuestionFocus, AnswerComposer, FeedbackPanel, useSpeechRecognition, useCountdown
    │   ├── results/          # ResultsPage, ScoreCard, AnswerBreakdown, SummaryCard
    │   ├── history/          # HistoryPage
    │   ├── progress/         # ProgressPage
    │   ├── profile/          # ProfilePage
    │   └── admin/            # AdminDashboardPage, AdminUsersPage, UserForm
    ├── lib/                  # format.ts (score %.1f, dates), constants.ts (libellés d'enums, icônes, positions rapides)
    └── pages/ErrorPage.tsx
```

### 7.3 Routage

| Route SPA | Remplace | Garde |
|---|---|---|
| `/login` (`?registered=true`) | `/login.xhtml` | publique ; si déjà connecté → `/dashboard` |
| `/register` | `/register.xhtml` | publique |
| `/` | — | redirige vers `/dashboard` |
| `/dashboard` | `/dashboard.xhtml` | `RequireAuth` |
| `/setup` (`?type=`) | `/setup.xhtml` | `RequireAuth` |
| `/session/:sessionId` | `/session.xhtml?sessionId=` | `RequireAuth` |
| `/results/:sessionId` | `/results.xhtml?sessionId=` | `RequireAuth` |
| `/history`, `/progress`, `/profile` | idem `.xhtml` | `RequireAuth` |
| `/admin/dashboard`, `/admin/users` | `/admin/*.xhtml` | `RequireAdmin` (sinon → `/dashboard`, comme `AuthFilter`) |
| `*` | `/error.xhtml` | page d'erreur (Go Home → `/dashboard` si connecté, sinon `/login`) |

En production, nginx redirige les anciennes URL `*.xhtml` (`/interview-ai/dashboard.xhtml` → `/dashboard`, `session.xhtml?sessionId=X` → `/session/X`…).

### 7.4 Authentification côté web

- Login : `POST /api/auth/login` ; le serveur pose le cookie ; on invalide la requête `['me']` puis on navigue vers `/dashboard`. L'erreur affichée est `error` du corps (« Invalid credentials »).
- Register : `POST /api/auth/register`, puis `/login?registered=true` (le jeton renvoyé dans le corps est ignoré par le web).
- Session courante : `GET /api/profile` (clé `['me']`, `staleTime` infini) ; un 401 renvoie vers `/login`.
- Logout : `POST /api/auth/logout`, puis vidage du cache de requêtes, puis `/login`.
- Intercepteur global : tout 401 sur une requête authentifiée vide le cache et renvoie vers `/login`.

### 7.5 Design system : portage fidèle

- **Tokens** : copie exacte de `:root` (couleurs `--deep-navy #0A0E1A`, `--navy-card #111827`, `--navy-border #1F2937`, `--electric-blue #3B82F6`, `--blue-light #60A5FA`, `--emerald #10B981`, `--amber #F59E0B`, `--rose #F43F5E`, textes `#F1F5F9 / #94A3B8 / #64748B / #475569`, `--surface #1E293B`, polices, rayons 8/12/16, ombres, verre).
- **Feuilles** `main.css`, `auth.css` et `session.css` copiées **telles quelles**. Seules modifications : ajuster les sélecteurs qui supposent la structure JSF (ex. `.btn-logout` sur `<h:commandLink>` devient un `<button>`), retirer les `!important` uniquement s'ils ne servaient qu'à battre Bootstrap, avec une capture pour vérifier.
- **Composants** : ils produisent le **même DOM et les mêmes classes** que le JSF (ex. `ScoreRing` = le SVG d'origine, `r=35`, `stroke-dasharray` calculé).
- Styles en ligne du legacy (admin, setup CV) : les remplacer par des classes nommées dans `main.css` (`.admin-stats-grid`, `.cv-drop-zone`, `.cv-file-preview`, `.alert-banner-success`…) **avec les mêmes valeurs**.
- Accessibilité : garder `aria-label` et `aria-pressed` ; ajouter le focus visible et les `label htmlFor`.

### 7.6 Remplacement de Bootstrap 5.3 (CSS vanilla)

Classes Bootstrap utilisées par le legacy, à réimplémenter **avec les valeurs Bootstrap 5.3 exactes** dans `utilities.css` :

- **Grille** : `row`, `g-0`, `g-2`, `g-3`, `col-4`, `col-md-4`, `col-md-5`, `col-md-6`, `col-md-7`, `col-lg-5`, `col-lg-7` (flex, gouttières via `--gutter-x/y`, points de rupture md 768 px, lg 992 px).
- **Flex et affichage** : `d-flex`, `d-none`, `flex-column`, `align-items-center`, `justify-content-between`, `gap-2`, `gap-4`, `h-100`, `w-100`.
- **Espacements** : `m-0`, `mb-1..4`, `mt-2..4`, `ms-1..3`, `p-3`, `p-4`, `px-4` (échelle 0.25/0.5/1/1.5 rem).
- **Texte** : `text-center`, `text-secondary` (couleur Bootstrap `rgba(33,37,41,.75)` / `#6c757d` **telle que rendue aujourd'hui**, à mesurer sur le legacy), `text-primary`, `small`.
- **Composants** : `table-responsive`, `spinner-border`, `spinner-border-sm` (keyframes `spinner-border`), `btn-sm`.
- **Reboot** : `h1`–`h6` (graisse 500, interligne 1.2, `margin-bottom .5rem`, tailles `calc(...)`), `p { margin-bottom: 1rem }`, `a` (couleur et soulignement), `button`, `input` (héritage de police), `table`.

> 🎯 Méthode : capturer le **rendu calculé** de chaque page legacy (outils de dev ou script Playwright `getComputedStyle`) pour les éléments concernés, puis l'imposer dans `utilities.css` et `reboot.css`. La comparaison de captures (§9) valide le résultat.

**Icônes Bootstrap utilisées** : `arrow-right`, `arrow-up`, `arrow-down`, `box-arrow-right`, `briefcase`, `bullseye`, `chat-square-text`, `check2`, `chevron-right`, `clock-history`, `code-slash`, `collection`, `envelope`, `exclamation-triangle`, `eye`, `eye-slash`, `file-earmark-person`, `file-earmark-text`, `fire`, `graph-up`, `house-door`, `lightbulb`, `lock`, `mic-fill`, `stop-fill`, `paperclip`, `people`, `person`, `play-circle`, `plus-circle`, `send-fill`, `shield-check`, `sliders`, `star`, `trophy`, `x-lg`.

### 7.7 Spécifications des pages

> Chaque page reprend le comportement de §3.2. On ne liste ici que la logique React et les sources de données.

**Login / Register** : `AuthLayout` (fond `.auth-page`, `.auth-card-glass` et les 4 faisceaux, `prefers-reduced-motion` respecté). `PasswordField` (classe `has-value`, bascule œil). Champs `required` en HTML. Pas de champ de confirmation : on envoie `{name, email, password}`.

**Dashboard** : `GET /api/dashboard?tz=<Intl…timeZone>`. Bandeau de stats ; `ProgressCard` avec `PillTabs` (5 / 10 / All) sur `chart.labels` et `chart.scores` (ordre chronologique, E5) ; `QuickStart` (liens `/setup?type=`) ; `RecentSessionsTable` (5 lignes, « Review » vers `/results/:id`).

**Setup** : `useReducer` avec l'état `{mode: 'gateway'|'cv'|'manual', step 0..5, type, position, difficulty, count, cv: {file, status, error}, aiSuggested: {type, position, difficulty, reasoning}}`.
- `?type=` valide : `mode=manual`, `step=1`, type présélectionné.
- CV : contrôles côté client, puis `POST /api/cv/analyze` (`FormData('file')`, la requête peut durer plus de 2 minutes, spinner affiché). Erreur : message `{error} Switching to manual setup.` puis `setTimeout(2500)` vers l'étape 1 (badges effacés). Succès : préremplissage, badges, carte du raisonnement, étape 5.
- Validation de l'étape 2 : message inline « Please enter a job position » dans un `.alert-error` (écart E6, au lieu d'`alert()`).
- Launch : `POST /api/sessions/start` (bouton désactivé et état de chargement), puis `/session/:sessionId`. Erreur : `.alert-error` « Failed to start session: {error} ».

**Session** (page la plus délicate) :
- Chargement : `GET /api/sessions/:id`.
  - `COMPLETED` : redirection vers `/results/:id`.
  - Questions triées par `order`. Question courante = première sans feedback ; index = `answeredCount + 1`. Si toutes les questions générées ont un feedback mais que la session est encore IN_PROGRESS (cas limite), proposer « End session » (`POST /end`).
  - Rappel de la question précédente = dernière question répondue, avec son `feedback.overallScore`.
- `useCountdown(60)` : couleurs et anneau `r=45`, `circumference = 2π×45` ; à 0, envoi si la réponse n'est pas vide. La durée vient de `SESSION_TIMER_SECONDS = 60` (parité ; `estimatedDurationSeconds` en backlog).
- Envoi : `POST /api/sessions/:id/answer` avec `{questionId, answerText}`, textarea vidée, bouton `is-loading` et `disabled`, `AbortController` au démontage. Ctrl+Entrée envoie.
- `FeedbackPanel` : ajoute `has-feedback` sur `#sessionBody`. Anneau = `feedback.overallScore` (sur 10). Barres : Relevance (`relevanceScore`), Clarity (`clarityScore`) et la **3e barre**, « Depth » (`depthScore / 10`) quand `sentimentScore == 0 && depthScore > 0`, sinon « Sentiment » (écart E2). Commentaire = `shortComment` ; « To improve » = `improvements`.
- « Next Question » : si `nextQuestion`, on met à jour le rappel de la question précédente, on incrémente l'index, la question apparaît en fondu au bout de 500 ms et le minuteur repart. Sinon (`sessionSummary` présent), `/results/:id` au bout de 1 s.
- Micro : `useSpeechRecognition({lang: 'fr-FR', interimResults: true, continuous: false})`, transcription dans la textarea, état `isRecording` (icône `mic-fill` / `stop-fill`, pulsation) ; non pris en charge : message d'origine.
- « Quit » : lien vers `/dashboard` (la session reste IN_PROGRESS).
- Erreur réseau ou 503 : bandeau `.alert-error` avec le message du serveur ; la réponse est **restaurée** dans la textarea (amélioration E7 : le legacy la perdait).

**Results** : `GET /api/history/:id/details`.
- Carte du score : `session.overallScore` et critères Relevance (`relevanceAvg`), Clarity (`clarityAvg`), plus Sentiment (`sentimentAvg`) **ou** Depth (moyenne des `depthScore / 10` des feedbacks) selon la règle E2.
- Répartition des réponses : questions **triées par `order`**, associées à leur feedback et à leur réponse (`answer.text`, ou `feedback.answerText` en repli pour les sessions classiques). Libellé « Question N » (parité) et texte de la question dans le détail (E3). Ligne repliable : réponse, 3 scores sur 10, Strengths, Improvements, Suggested answer.
- `SummaryCard` (E4) : `globalAssessment`, `readinessLevel` (badge), `topStrengths`, `priorityImprovements`, `recommendedResources`, affichée quand ces champs existent sur la session.

**History** : `GET /api/history?page=&size=20` avec un pagineur (E8) ; colonnes, badges et actions de §3.2 ; date formatée (E9).

**Progress** : `GET /api/progress` ; `LineChart` (Score Trend) et `BarChart` (Sessions Overview) avec les options exactes de `charts.js`.

**Profile** : `GET /api/profile` ; `PUT /api/profile` avec `{name: <nom actuel>, targetPosition}` ; succès « Profile updated. » (`.alert-success`), sinon `.alert-error`.

**Admin Dashboard** : `GET /api/admin/dashboard`. Cartes de stats ; tableau trié côté client (userId ou startedAt, bascule asc/desc ; startedAt desc par défaut) ; Review vers `/results/:id` ; Delete après `confirm()` (texte d'origine), `DELETE /api/admin/sessions/:id`, puis rechargement.

**Admin Users** : `GET /api/admin/users` et `GET /api/admin/dashboard` (pour compter les sessions par `userId`). Formulaires de création et d'édition (`POST` et `PUT`), suppression (`DELETE`, confirmation d'origine) ; Edit et Delete masqués pour l'utilisateur courant (`profile.id`) ; messages d'origine (`Failed to create user: {error}`…).

### 7.8 Client HTTP et gestion d'erreurs

```ts
// api/client.ts (signature cible)
export class ApiError extends Error { status: number; body?: { error?: string; message?: string } }
export async function api<T>(path: string, init?: RequestInit & { json?: unknown }): Promise<T>
// - base = import.meta.env.VITE_API_BASE ?? '/interview-ai/api'
// - credentials: 'include' ; headers: 'X-Requested-With: XMLHttpRequest' (+ 'X-AI-Provider' si préférence locale)
// - corps vide (204 ou Content-Length 0) → undefined
// - !ok → ApiError(status, json ou texte) ; 401 → événement global 'unauthorized'
```

### 7.9 Libellés et formats (`lib/constants.ts`, `lib/format.ts`)

- `INTERVIEW_TYPES` : TECHNICAL → « Technical » / 💻 / `bi-code-slash` / `badge-technical` ; HR → « Human Resources » / 🤝 / `bi-chat-square-text` / `badge-hr` ; DOMAIN → « Domain Specific » / 📊 / `bi-briefcase` / `badge-domain`.
- `DIFFICULTIES` : JUNIOR, MID, SENIOR, avec les libellés et descriptions de §3.2.
- `QUICK_POSITIONS` : les 5 puces.
- `formatScore(n)` → `n.toFixed(1)` ; `formatDate(iso)` → `Intl.DateTimeFormat` (E9) ; durée estimée `~{n*2} minutes`.
- Les textes de l'interface restent en **anglais**, comme le legacy.

### 7.10 Écarts assumés par rapport au legacy

| # | Écart | Raison |
|---|---|---|
| E1 | Le web utilise le parcours **adaptatif** (`/sessions/*`) et non le parcours classique. | Parité avec Android, feedback plus riche (ADR-12). |
| E2 | 3e critère affiché : **Depth** quand le sentiment n'est pas calculé (parcours adaptatif). | Sinon la barre afficherait toujours 0. |
| E3 | Texte de la question affiché dans le détail des résultats. | Le legacy n'affichait que « Question N ». |
| E4 | Carte de synthèse de session (évaluation globale, niveau de préparation, ressources) sur la page de résultats. | Donnée déjà produite et stockée, visible sur Android. |
| E5 | Graphique du dashboard dans l'ordre chronologique. | Corrige A9. |
| E6 | Erreurs de validation inline (pas d'`alert()`). | UX ; même style `.alert-error`. |
| E7 | La réponse est restaurée après une erreur d'envoi. | Le legacy la perdait. |
| E8 | Historique paginé (taille 20). | L'API pagine (taille au plus 100). |
| E9 | Dates lisibles au lieu de l'ISO brut. | Lisibilité. |
| E10 | Résultats protégés par la propriété de la session (admins exceptés). | Faille A2. |
| E11 | Anneau du minuteur de session visible (piste grise, arc coloré qui part du haut). | Corrige A16 (disque noir du legacy), D-028. Le minuteur est masqué dans les captures de parité. |

> Toute autre différence visible est un **bug de parité**.

---

## 8. Infrastructure, Docker et observabilité

### 8.1 Images

- `backend/Dockerfile` : build multi-étapes (`maven:3.9-eclipse-temurin-21`, avec dépendances mises en cache via `dependency:go-offline`, puis `package -DskipTests`), exécution en `eclipse-temurin:21-jre` avec un utilisateur non-root et le jar découpé en couches (`layertools`). `HEALTHCHECK` sur `/interview-ai/actuator/health`.
- `web/Dockerfile` : `node:22-alpine` (`npm ci && npm run build`), puis `nginx:alpine` avec `nginx.conf` :
  - `location / { try_files $uri /index.html; }` (repli SPA) ;
  - `location /interview-ai/api/ { proxy_pass http://backend:8080; proxy_read_timeout 600s; proxy_send_timeout 600s; client_max_body_size 10m; }` ;
  - redirections des anciennes URL `*.xhtml` (§7.3), gzip, `Cache-Control` long sur les assets avec empreinte et `no-cache` sur `index.html`, en-têtes de sécurité (CSP compatible chart.js, `X-Content-Type-Options`, `Referrer-Policy`).

### 8.2 `infra/docker-compose.yml` (nouvelle stack)

| Service | Image | Port hôte | Notes |
|---|---|---|---|
| `ollama` | `ollama/ollama` | 11434 | volume `ollama_models` (repris du legacy) |
| `ollama-pull` | `ollama/ollama` | — | télécharge `mistral:7b` une seule fois |
| `backend` | build `../backend` | **8080** | **même port et même contexte** : Android ne change pas ; `.env` (mêmes variables) ; secret Firebase monté en `/run/secrets/firebase-service-account.json` avec `FIREBASE_CREDENTIALS_PATH=file:/run/secrets/...` |
| `web` | build `../web` | **8081** (configurable) | relaie `/interview-ai/api` vers `backend:8080` |
| `prometheus` | `prom/prometheus` | 9090 | `infra/monitoring/prometheus.yml` (cible `backend:8080`, même chemin et même token) |
| `grafana` | `grafana/grafana` | 3000 | dashboard `ai-performance.json` copié, panneaux JVM adaptés (ADR-10) ; mot de passe admin lu dans `.env` (et non en dur) |

> Ne pas lancer la stack legacy et la nouvelle en même temps (conflit sur le port 8080), sauf pour le harnais de parité : le legacy y est lancé sur **8090**.

### 8.3 CI (GitHub Actions)

- `backend.yml` : JDK 21, `mvn -B verify` (unitaires, ArchUnit, intégration Testcontainers avec émulateur Firestore et WireMock, JaCoCo au-dessus de 80 % sur domain et application), puis Spotless.
- `web.yml` : Node 22, `npm ci`, `lint`, `typecheck`, `test`, `build`, puis Playwright (E2E avec MSW ou backend de test).
- `contract.yml` (manuel ou nocturne) : harnais de parité legacy contre nouveau backend (§9.2).
- Android : aucun changement.

---

## 9. Stratégie de tests et harnais de parité

### 9.1 Pyramide

| Niveau | Outils | Contenu minimal |
|---|---|---|
| Domaine | JUnit 5, AssertJ | `AdaptiveDifficultyPolicy` (bornes 45 et 75, valeur 50 par défaut), `SessionScoring`, `UserDashboardCalculator` (streak sur changement de jour et de fuseau, type le plus fréquent, moyenne), `ScoreFormat` (locale). |
| Application | JUnit, fakes en mémoire pour tous les ports | Chaque cas d'usage : chemin nominal, propriété, idempotence de `submitAdaptiveAnswer` (dernière question ou non), session non IN_PROGRESS, dernière question → synthèse, mise à niveau des anciens hash, auto-suppression et auto-rétrogradation interdites, pagination de l'historique. |
| Adaptateur Firestore | Testcontainers (émulateur Firestore) | Aller-retour de chaque entité, noms de champs exacts (lecture du document brut), valeurs par défaut, tris, suppressions en cascade. |
| Adaptateur IA | WireMock | Corps de requête (**prompts identiques au legacy** : instantané texte), en-têtes, parsing nominal, JSON entouré de texte (Ollama), balises de code, replis, asymétrie des erreurs, métriques incrémentées. |
| Adaptateur PDF | fixtures | PDF texte, PDF image (moins de 100 caractères), PDF corrompu. |
| Adaptateur REST | `@WebMvcTest` + MockMvc | **Instantanés JSON** de chaque endpoint (§4.2), codes et corps d'erreur (§4.1 et table de §6.4), règles de sécurité (cookie ou Bearer, 401/403 par chemin, en-tête CSRF), multipart. |
| Bout en bout backend | `@SpringBootTest` + émulateur + WireMock | Scénario complet : inscription, connexion, démarrage, N réponses, état, fin, historique, détails, administration. |
| Web unitaire | Vitest, RTL, MSW | Réducteur du setup, minuteur, panneau de feedback (règle E2), gardes de route, client HTTP (401, corps vide). |
| Web E2E | Playwright | Parcours utilisateur et admin complets avec un backend de test (fournisseur d'IA fictif). |
| **Visuel** | Playwright `toHaveScreenshot` | Captures legacy et nouvelles pour les 12 écrans et leurs états (étapes du setup, session avec et sans feedback, résultats dépliés, formulaires admin). Seuil de tolérance faible (environ 1 %) ; écarts E2 à E9 masqués. |
| **Android** | Recette manuelle | §9.3. |

### 9.2 Harnais de parité legacy / nouveau (élément clé)

Principe : faire tourner **les deux backends** sur la **même** source de données et la **même** IA déterministe, rejouer le même scénario, puis comparer les réponses normalisées.

1. **Firestore** : émulateur partagé (`FIRESTORE_EMULATOR_HOST`). Le legacy accepte un faux `firebase-service-account.json` de format valide.
2. **IA déterministe** : WireMock qui imite **Ollama** (`/api/chat`) avec des réponses fixées par opération (repérée par un motif dans le prompt). Les deux backends sont lancés avec `AI_PROVIDER=ollama` et `OLLAMA_API_URL=http://wiremock:8080`.
3. **Scénario** (script `backend/src/test/contract/scenario.http` ou JUnit + RestAssured) : couvre les 24 endpoints, nominaux et en erreur (champs manquants, mauvais propriétaire, jeton absent, jeton expiré, non admin, PDF invalide, fichier trop gros…).
4. **Normalisation** : masquer les UUID, les dates et le jeton ; comparer **statut, en-têtes utiles (`Content-Type`, `Content-Length` = 0) et corps** à l'aide de JSON canonique (ordre des clés ignoré, ordre des tableaux conservé sauf pour feedbacks et answers).
5. **Jetons croisés** : un jeton émis par le legacy est accepté par le nouveau backend, et inversement.
6. **Données croisées** : une session démarrée sur le legacy se poursuit sur le nouveau backend.
7. Les résultats de référence sont versionnés dans `backend/src/test/resources/contract/legacy/`.

### 9.3 Recette Android (checklist, l'app pointée sur le nouveau backend)

- [ ] Splash et onboarding, inscription, connexion, déconnexion ; un jeton expiré ramène au login (401).
- [ ] Bascule du fournisseur d'IA dans le profil (Ollama / Claude) et prise en compte effective (logs et métriques par fournisseur).
- [ ] Setup manuel et setup par CV (PDF réel, PDF scanné qui doit afficher l'erreur, fichier de plus de 5 Mo).
- [ ] Session complète (texte et voix), reprise d'une session interrompue, réponse envoyée deux fois (idempotence), fin anticipée.
- [ ] Résultats, historique paginé, détail d'une session, écran de progression.
- [ ] Mise à jour du profil (nom et poste visé).
- [ ] Admin : tableau de bord, liste des utilisateurs, création, édition, promotion, rétrogradation (refusée sur soi-même), suppression, suppression de session.
- [ ] Statut de santé de l'IA.

---

## 10. Phases d'implémentation et checklists

> Ordre recommandé : le backend d'abord (contrat Android verrouillé par les tests), puis le web. Les phases 5 et 6 peuvent démarrer **en parallèle** de la phase 4, dès que les DTO et l'OpenAPI sont figés, en développant le web contre MSW.

### Phase 0 : préparation (en cours : références de parité)
- [x] Renommer `backend/` en `legacy/` (`git mv`, secrets locaux déplacés avec).
- [x] Créer `backend/` et `web/`.
- [x] Rédiger ce plan.
- [x] Figer les versions du backend dans le §13 (D-006). Celles du web le seront en phase 5.
- [x] Mettre à jour le `README.md` racine (chemins `legacy/`, statut de la migration).
- [ ] Rendre le legacy lançable contre l'émulateur Firestore et le faux Ollama (WireMock), puis **capturer les réponses de référence** du harnais (§9.2).
- [ ] Capturer les **références visuelles** des 12 écrans legacy et mesurer les styles calculés de Bootstrap (§7.6).

**Fin de phase** : références JSON et visuelles versionnées ; versions figées.

### Phase 1 : squelette backend ✅
- [x] POM parent et 8 modules, plugins compiler 21, surefire et jacoco. Failsafe ajouté en phase 3 avec les premiers tests d'intégration (`*IT`) ; Spotless reporté (pas de formateur imposé pour l'instant).
- [x] `InterviewAiApplication` (bootstrap), `application.yml` (§6.8), `InterviewProperties` validée : le démarrage échoue si `JWT_SECRET` ou `METRICS_TOKEN` manquent (testé).
- [x] Tests ArchUnit (§6.1) : 5 règles, dont l'absence de Spring, Jackson, Firestore, JJWT et PDFBox dans le domaine et l'application.
- [x] Dockerfile backend (multi-étapes, utilisateur non root), workflow CI `.github/workflows/backend.yml`.
- [x] Actuator health opérationnel sur `/interview-ai/actuator/health` (test de démarrage sur port aléatoire).

> Le câblage des services (`UseCaseConfig`) attend les adaptateurs de la phase 3 : sans implémentation des ports, le contexte Spring ne démarrerait pas.

**Fin de phase** : `mvn verify` passe ; l'image démarre ; la CI est verte.

### Phase 2 : domaine et application ✅
- [x] Modèle de domaine en `record` immuables, enums (libellés, icônes, descriptions), exceptions (messages exacts).
- [x] Politiques : difficulté adaptative, scoring, statistiques du dashboard (fuseau fourni, A8 ; ordre chronologique, E5), format des scores.
- [x] Ports entrants (19 cas d'usage) et sortants (§6.3).
- [x] Services de cas d'usage : authentification, profil, sessions adaptatives (avec exécuteur parallèle), session classique (contrôle de propriété, A1), historique, CV, santé, administration, benchmark, dashboard web, progression.
- [x] Fakes en mémoire et tests unitaires (§9.1) : 46 tests sans infrastructure.

> Couverture JaCoCo (lignes) : application 96 %, domaine 56 %. Le chiffre du domaine ne compte que ses propres tests : les méthodes `with…` et les fabriques de `Feedback` sont exercées par les tests de l'application. À relever par des tests directs ou un rapport agrégé (`jacoco:report-aggregate`) en phase 3.

> Restent à l'adaptateur REST, pour la parité : A10 (`UserNotFoundException` sur `PUT /admin/users/{id}` traduite en 500) et le message « User not found » sans id sur `/profile`.

**Fin de phase** : couverture au-dessus de 80 % ; tous les scénarios métier de §3.3 testés sans infrastructure.

### Phase 3 : adaptateurs sortants ✅
- [x] **Security** : JJWT (claims, durée de vie, algorithme dérivé de la clé), BCrypt(12) avec ancien SHA-256.
- [x] **Firestore** : config des identifiants et de l'émulateur, 5 repositories, mappers aux noms exacts, valeurs par défaut, tests sur émulateur.
- [x] **PDF** : extracteur PDFBox, fixtures.
- [ ] **IA** : clients HTTP Claude et Ollama, prompts copiés **mot pour mot**, parsing, replis, asymétrie des erreurs, registre et repli de fournisseur, métriques Micrometer (noms et buckets legacy), tests sur faux serveur HTTP (JDK `HttpServer`, sans WireMock).
- [x] `AdapterConfig` et `UseCaseConfig` : tous les ports et les 10 services câblés en `@Bean` ; exécuteur `aiTaskExecutor` (threads démons) ; test de démarrage `everyUseCaseIsWired`.

> Couverture JaCoCo (instructions / branches) : domaine 96 % / 88 % (tests directs ajoutés, `ModelTest`), application 95 % / 77 %, security 96 % / 78 %, firestore 97 % / 74 % (avec l'IT sur émulateur), pdf 100 %, IA 93 % / 73 %. 106 tests, 0 échec.

> Firestore : `FIRESTORE_EMULATOR_HOST` (ou `interview.firebase.emulator-host`) bascule sur l'émulateur. `FirestoreRepositoriesIT` utilise cette variable si elle est définie, sinon Testcontainers (image `google-cloud-cli:emulators`), et se désactive sans Docker.

> Pour la phase 4 (`/api/metrics`) : les métriques JVM de Micrometer ne portent pas les mêmes noms que les métriques `hotspot` du legacy. Seules les métriques `ai.*` sont garanties identiques ; décider si `/api/metrics` doit renommer ou documenter l'écart.

**Fin de phase** : tous les adaptateurs testés en isolation ; un instantané des prompts identique au legacy.

### Phase 4 : adaptateur REST et sécurité (code fait, harnais et recette Android à faire)
- [x] DTO `record` qui reproduisent §4.2 (dont `formatted*`), mappers.
- [x] Les 24 contrôleurs et endpoints, plus W1 et W2.
- [x] `RestExceptionHandler` (table §6.4) et messages 400 exacts.
- [x] Spring Security : filtre JWT (Bearer, puis cookie), `LegacyAuthErrorResponder`, règles par chemin, cookie posé au login et supprimé au logout, filtre CSRF (ADR-08).
- [x] `AiProviderResolver` (`X-AI-Provider`) branché sur toutes les routes d'IA.
- [x] Multipart (10 Mo côté serveur, règle des 5 Mo dans le code).
- [x] `/api/metrics` (token statique ou JWT ADMIN), `/api/benchmark/ai`.
- [x] Génération de `docs/openapi.yaml`.
- [ ] **Harnais de parité vert** (§9.2) et **recette Android** (§9.3).

> Tests de la phase : `JsonContractTest` (forme exacte des JSON, `formatted*`, `null` conservés), `ErrorMappingTest` (table §6.4, messages 400), `SecurityTest` (401/403 chemin par chemin, garde-fou « tout endpoint mappé est protégé », cookie, CSRF, métriques) sur MockMvc ; `ApiEndToEndIT` rejoue de bout en bout, sur l'émulateur Firestore et un faux Ollama, le parcours Android (inscription → session adaptative → synthèse → historique → progression), l'analyse de CV, le parcours web par cookie et l'administration avec `/api/metrics` ; `OpenApiContractTest` fige `backend/docs/openapi.yaml`.

> Reste ouvert : le harnais §9.2 a besoin du legacy lancé sur le même émulateur avec un WireMock Ollama (références de phase 0 non capturées) ; la recette §9.3 a besoin d'un appareil ou d'un émulateur Android. Le nouveau backend ne remplace donc pas encore le legacy pour Android.

**Fin de phase** : le nouveau backend remplace le legacy pour Android sans régression, ce qui est le **jalon majeur**.

### Phase 5 : squelette web ✅ (sauf captures comparées au legacy)
- [x] Vite, React, TypeScript strict, ESLint, Prettier, Vitest, Playwright, MSW.
- [x] Polices `@fontsource`, `bootstrap-icons`, logos copiés.
- [x] `styles/` : tokens, reboot, utilities (§7.6), `main`, `auth` et `session` copiés.
- [x] Client HTTP (§7.8), types d'API, TanStack Query, `AuthProvider`, gardes, routeur (§7.3).
- [x] `AppLayout` (sidebar, topbar, lien actif, section admin), `AuthLayout`, `ErrorPage`.
- [x] Proxy Vite, Dockerfile, `nginx.conf`, CI `web.yml`.
- [ ] Captures du layout comparées au legacy (il faut le legacy lancé : références de phase 0).

> Tests : 19 Vitest (client HTTP, gardes, layout, connexion, inscription, déconnexion, 401 global) et 3 Playwright sur l'API simulée (`npm run dev:mock`), dont un contrôle des styles calculés (polices, couleurs, largeur de la sidebar). L'image nginx a été vérifiée : repli SPA, redirections `*.xhtml`, en-têtes de cache et de sécurité, aucune violation de la CSP.

> Les pages de la phase 6 sont des emplacements (`PendingPage`) branchés sur leurs routes et leurs titres d'onglet (remplacés par les vraies pages en phase 6). Login et Register sont déjà portés, car la coquille ne se visite pas sans eux.

**Fin de phase** : coquille navigable ; captures du layout conformes au legacy.

### Phase 6 : pages web ✅ (sauf captures comparées au legacy)
- [x] Login, Register (faits en phase 5).
- [x] Dashboard (W1, graphique et onglets, démarrage rapide, sessions récentes).
- [x] Setup (passerelle, CV, 5 étapes, lancement).
- [x] **Session** (minuteur, focus, micro, panneau de feedback, reprise, enchaînement, fin).
- [x] Results (carte du score, critères avec règle E2, détail repliable, synthèse).
- [x] History (pagination, Review / Resume).
- [x] Progress (2 graphiques).
- [x] Profile.
- [x] Admin Dashboard (stats, tri, revue, suppression).
- [x] Admin Users (CRUD, comptage des sessions, garde « soi-même »).
- [x] Tests unitaires et E2E par page.
- [ ] Captures comparées au legacy (il faut le legacy lancé : références de phase 0).

> Tests : 46 Vitest (dont 27 sur les pages : dashboard, historique paginé, progression, profil, résultats et 404/403, setup manuel et par CV avec repli, session adaptative avec enchaînement, E7, minuteur à 0 et reprise, admin sessions et utilisateurs) et 5 Playwright, dont un parcours complet setup → session de 5 questions → résultats → historique et un parcours admin. L'API est simulée en mémoire par MSW (`web/src/mocks`), avec des règles simplifiées (score selon la longueur de la réponse). La saisie vocale (Web Speech API) n'est pas testable dans jsdom ni dans Chromium sans micro : à vérifier à la main.

> Bug trouvé par l'E2E et corrigé : pendant les 500 ms entre « Next Question » et l'affichage de la question suivante, une réponse envoyée partait sur la question précédente (D-024).

**Fin de phase** : toutes les fonctionnalités de §3.2 cochées dans la matrice ci-dessous.

### Phase 7 : infrastructure ✅ (sauf essai sur le vrai projet Firebase)
- [x] `infra/docker-compose.yml` (§8.2), `.env.example` à la racine de `infra/`, surcharge `docker-compose.emulator.yml` (émulateur Firestore, sans compte de service).
- [x] `infra/monitoring` : Prometheus (cible `backend`), Grafana (dashboard repris, 3 requêtes JVM adaptées, mot de passe dans `.env`).
- [x] Vérifier dans Grafana les métriques d'IA par fournisseur et par opération, et le taux d'erreur.
- [x] Documentation `infra/README.md` (démarrage, ports, secrets, modèle Ollama léger).
- [x] `HEALTHCHECK` dans `backend/Dockerfile` (§8.1).
- [ ] Lancer la stack avec le vrai compte de service Firebase (base de test dédiée) : seule la voie émulateur a été exécutée.

> Vérification faite sur la stack réelle (6 conteneurs construits depuis `backend/` et `web/`, émulateur Firestore, faux Ollama déterministe en place d'Ollama) : le backend passe `healthy`, nginx sert la SPA et relaie l'API (inscription, connexion, session adaptative de 2 questions avec fournisseur `ollama`, échec 503 avec `claude` sans clé), la redirection `login.xhtml` fonctionne, `/api/metrics` répond 401 sans jeton. Prometheus voit la cible `up` avec le jeton venu de `METRICS_TOKEN`. Les 19 requêtes des 12 panneaux du tableau de bord Grafana renvoient des séries : latence p50/p95/p99 et débit par fournisseur, latence par opération, taux d'erreur (100 % pour `claude`, sans clé), distribution de longueur de prompt, mémoire et threads JVM. Le volume `interview-ai-ollama-models` est resté intact.

### Phase 8 : recette de parité et durcissement (en cours)
- [ ] Matrice de parité (ci-dessous) 100 % cochée : reste la colonne Android (recette §9.3, appareil ou émulateur requis). Le harnais d'API §9.2 est fait (voir ci-dessous).
- [x] Captures comparées vertes (hors écarts E listés) : `infra/parity/` (legacy sur l'émulateur avec faux compte de service et faux Ollama), 19 références dans `web/e2e/parity/baseline/`, `npm run parity:compare` : 13 tests verts à 1 %.
- [x] Harnais de parité d'API §9.2 : `infra/parity/contract.mjs`, 83 cas rejoués sur le legacy puis sur le nouveau backend, 0 écart.
- [x] Sécurité, partie dynamique (stack réelle, émulateur) : voir le constat ci-dessous.
- [ ] Sécurité, dépendances Java : analyse OWASP dependency-check ou Trivy sur `backend/` (Maven Central a limité l'adresse IP pendant l'essai ; à lancer en CI avec `~/.m2` en cache).
- [x] `npm audit` : 0 vulnérabilité (production et développement) ; ajouté à la CI `web.yml` (`--omit=dev --audit-level=high`).
- [x] Performance : temps de réponse hors IA et parallélisme du feedback et de la question vérifiés (voir ci-dessous).
- [x] Accessibilité : axe-core (WCAG 2 A et AA) sur 18 états d'écran, `web/e2e/a11y.spec.ts` : zéro violation critique. Seule règle en défaut : `color-contrast` (sérieuse), voir D-031.

> **Captures comparées (legacy lancé sur l'émulateur Firestore, faux compte de service, faux Ollama ; `infra/parity/README.md`)** : en mode strict (0,01 %), Dashboard, History, Progress, Profile, Admin Dashboard, Admin Users, Setup et les états du parcours sont identiques au pixel près. Écarts restants : Login, Register et page d'erreur (0,2 % au plus, anticrénelage du texte) ; Results et Results avec détail ouvert (écarts assumés E2, E3, E4). **Bug de parité trouvé et corrigé** : les pages Progress et Setup enveloppaient le titre et le sous-titre dans un `<div>` de plus que le legacy, ce qui plaçait le sous-titre à droite du titre ; `ProgressPage.tsx` et `SetupPage.tsx` rendent maintenant les deux éléments directement dans `.page-header`. Les ports : le backend du harnais écoute sur `BACKEND_PORT` (8080 par défaut, 8082 si le port est occupé).
>
> **Revérification du 2026-12-07 (stack reconstruite, legacy comparé au nouveau)** : backend `mvn verify` : 152 tests, 0 échec ; web : `tsc`, lint, Prettier, 46 Vitest et 8 E2E (axe-core compris) au vert ; harnais d'API : 83 cas, 0 écart ; captures à 1440 px : 13 tests verts à 1 % (strict : mêmes 5 écarts connus, texte d'anticrénelage et E2 à E4). **Mise en page responsive** (`PARITY_WIDTH`, page entière, références `baseline-768/` et `baseline-390/`) : à 390 px, 10 tests sur 12 pixel-identiques ; les deux autres sont les pages de résultats (E2, E4) ; à 768 px s'ajoute Progress, plus haute d'1 px (hauteur du canvas 274,4 px avec Chart.js 4.6 contre 274 avec la 4.4.0 du legacy, contenu identique). **Deux bugs de parité trouvés et corrigés** : (1) en largeur étroite, les libellés `visually-hidden` des colonnes d'actions (History, Dashboard, Admin) échappaient au défilement du tableau et élargissaient la page (734 px de large à 390 px) : `.table-responsive` est désormais `position: relative` (`utilities.css`) ; (2) l'anneau du minuteur (E11). **Parcours réel du nouveau web sur le vrai backend** (sans MSW) : connexion, setup, 5 questions avec feedback, résultats, historique, progression : vert (`npm run parity:real`). `playwright.config.ts` ignore désormais `e2e/parity` (les tests de parité exigent le legacy, la CI les aurait lancés).

> **Harnais d'API (§9.2)** : 83 cas, 0 écart de statut, de corps ou de champ. Différences permises et constatées : `GET /profile` expose en plus `id` (P1, additif) ; les erreurs 401, 403, 404 et 400 du legacy portaient une page HTML de Tomcat ou JSF, le nouveau renvoie un corps vide ou `{"error": …}` avec le même statut (aucun client ne lit ce corps). Défaut du legacy reproduit à l'identique : `POST /auth/register` accepte un nom, un e-mail et un mot de passe vides (200 avec jeton), à traiter en backlog. Les jetons émis par l'un sont acceptés par l'autre (P3).

> **Sécurité (revue sur la stack Docker, via nginx et en direct)** : conforme sur : accès aux sessions d'un autre utilisateur (GET, answer, end, détails d'historique : 403 ou 400 selon le contrat Android, jamais de données), endpoints `/admin/*` et `/benchmark/*` refusés à un USER (y compris création d'un ADMIN), jeton à signature modifiée, jeton `alg=none` et payload `ADMIN` avec l'ancienne signature : refusés ; cookie `interview_jwt` en `HttpOnly; SameSite=Strict; Path=/interview-ai` ; requête mutante par cookie sans `X-Requested-With` : 403, avec : 200 ; `/actuator/*` hors `health`, springdoc, console : 404 ; JSON malformé : 400 propre ; aucune trace de pile ni de détail interne dans les corps d'erreur 500 (`Internal server error`) ; aucun mot de passe, jeton ni prompt complet dans les journaux ; upload : 6 Mo → 400 métier, 11 Mo → 400 direct et 413 nginx, `.txt` → 400, faux PDF → 400 ; `/api/metrics` : 401 sans jeton ou avec un JWT USER, comparaison du jeton statique en temps constant ; en-têtes backend `nosniff`, `X-Frame-Options: DENY`, `Cache-Control: no-store` ; en-têtes nginx CSP stricte, `Referrer-Policy`, `X-Frame-Options`. Écarts relevés, tous hérités du legacy ou en backlog (§12) : aucune limitation de débit sur le login, le rôle d'un jeton reste valable 24 h après une rétrogradation, le message d'une valeur d'enum invalide cite le nom d'une classe du legacy (parité du corps d'erreur Android), pas de HSTS (à poser sur le proxy TLS), page 413 de nginx en HTML.

> **Performance (émulateur Firestore, 10 requêtes simultanées, 300 requêtes par endpoint, conteneurs Docker sur une machine de développement)** : p95 hors IA de 33 à 62 ms (`/profile` 47, `/history` 44, `/dashboard` 53, `/progress` 33, `/sessions/{id}` 62, `/history/{id}/details` 39), contre 300 ms demandés. Exception : `POST /auth/login`, p50 431 ms et p95 527 ms, dû au coût BCrypt 12 imposé par la compatibilité des hash (P3), identique au legacy. Parallélisme : avec un faux Ollama à 1,0 s par appel, une réponse non finale (analyse, puis feedback et question suivante en parallèle) prend 2,07 s au lieu de 3 s ; la réponse finale (analyse, feedback, synthèse) 3,1 s.

### Phase 9 : bascule (en cours)
- [x] La stack par défaut devient `infra/docker-compose.yml` : le démarrage rapide du README racine pointe vers `infra/` (backend 8080, web 8081). `legacy/docker-compose.yml` n'est plus documenté que comme archive (`legacy/` n'est pas modifié, P7).
- [x] README racine : schéma Mermaid hexagonal, badges (Spring Boot, React, TypeScript), démarrage rapide, structure du dépôt, lien vers ce plan ; `legacy/` présenté comme archive.
- [x] Notes de version : `RELEASE_NOTES.md` (écarts E1 à E11, correctifs A, comportements conservés, limites connues).
- [ ] Tag `v2.0.0` : non créé, décidé de le poser après la recette Android §9.3 et l analyse des dépendances Java (D-032).
- [x] Sort de `legacy/` : archive en lecture seule dans le dépôt (D-032).

### Matrice de parité fonctionnelle

> Colonne Backend : ☑ = implémenté et couvert par les tests du nouveau backend (unitaires, MockMvc, `ApiEndToEndIT`) et comparé au legacy par `infra/parity/contract.mjs` (83 cas, 0 écart).
> Colonne Web : ☑ = implémenté et couvert par Vitest et Playwright sur l'API simulée ; captures comparées au legacy faites en phase 8 (13 tests, 1 %).

| Fonctionnalité | Backend | Web | Android OK |
|---|---|---|---|
| Inscription / connexion / déconnexion | ☑ | ☑ | ☐ |
| Garde d'authentification et garde admin | ☑ | ☑ | ☐ |
| Mise à niveau des anciens hash SHA-256 | ☑ | — | ☐ |
| Profil (lecture, modification du poste visé et du nom) | ☑ | ☑ | ☐ |
| Setup manuel (5 étapes, positions rapides, `?type=`) | — | ☑ | — |
| Analyse de CV (PDF, 5 Mo, erreurs, préremplissage, badges, raisonnement) | ☑ | ☑ | ☐ |
| Démarrage de session adaptative | ☑ | ☑ | ☐ |
| Réponse texte et voix, minuteur 60 s, Ctrl+Entrée | ☑ | ☑ (voix : à vérifier à la main) | ☐ |
| Feedback (anneau, barres, commentaire, axes d'amélioration) | ☑ | ☑ | ☐ |
| Difficulté adaptative et question suivante en parallèle | ☑ | — | ☐ |
| Idempotence de la réponse | ☑ | ☑ (envoi bloqué, D-024) | ☐ |
| Reprise de session | ☑ | ☑ | ☐ |
| Fin anticipée (`/end`) | ☑ | ☑ (cas limite) | ☐ |
| Synthèse de fin de session | ☑ | ☑ | ☐ |
| Résultats (score, critères, détail) | ☑ | ☑ | ☐ |
| Historique (pagination, Review / Resume) | ☑ | ☑ | ☐ |
| Dashboard (4 stats, graphique, démarrage rapide, récentes) | ☑ | ☑ | — |
| Progression (courbe et barres) | ☑ | ☑ | ☐ |
| Admin : stats et sessions (tri, revue, suppression) | ☑ | ☑ | ☐ |
| Admin : utilisateurs (CRUD, comptage, garde soi-même, promotion et rétrogradation) | ☑ | ☑ (rôle modifié par le formulaire d'édition, comme le legacy) | ☐ |
| Choix du fournisseur d'IA (`X-AI-Provider`) | ☑ | (backlog) | ☐ |
| Santé de l'IA | ☑ | — | ☐ |
| Benchmark des fournisseurs | ☑ | — | — |
| Métriques Prometheus et dashboard Grafana | ☑ (Grafana vérifié en phase 7) | — | — |

---

## 11. Risques et parades

| Risque | Impact | Parade |
|---|---|---|
| Dérive du JSON (`float` contre `double`, champs `formatted*`, `null` omis, dates sérialisées) | Android casse sans bruit | DTO explicites (ADR-13), instantanés JSON, harnais de parité |
| Codes 401/403 différents | Déconnexions intempestives ou absence de déconnexion sur Android | `LegacyAuthErrorResponder` et tests par chemin (A12) |
| JWT incompatible (algorithme, encodage de la clé) | Utilisateurs déconnectés | Même bibliothèque JJWT, test de jetons croisés |
| Hash BCrypt et anciens hash | Connexion impossible | `BCryptPasswordEncoder` compatible `$2a$`, tests sur des hash générés par jBCrypt |
| Timeouts sur les appels d'IA lents (Ollama sur CPU) | 504 côté web | `proxy_read_timeout 600s`, timeout de connexion Tomcat, pas de timeout asynchrone, état de chargement côté UI |
| Rendu visuel sans Bootstrap | Écart de design | Mesure des styles calculés et captures comparées |
| Noms des métriques JVM avec Micrometer | Panneaux Grafana vides | Adapter les 3 requêtes JVM (ADR-10) |
| Différences entre l'émulateur Firestore et la production | Bug en prod | Recette finale sur le vrai projet Firebase (base de test dédiée) |
| Cookie et CSRF mal configurés | Faille ou connexion impossible | SameSite=Strict, en-tête obligatoire, tests MockMvc dédiés |
| Prompts modifiés involontairement | Qualité de l'IA différente | Prompts copiés à l'identique et tests d'instantané du texte |
| Glissement du périmètre (améliorations pendant la migration) | Retard | Règle P5 : backlog §12 |

---

## 12. Backlog post-migration

- Alias additifs pour Android : `Answer.answerText` et `Feedback.comments` / `improvedAnswer` (corrige A4 et A5 sans toucher l'app).
- Codes d'erreur plus justes (404 sur un utilisateur introuvable, 403 au lieu de 400 pour « Access denied » sur `/answer`), **après** validation de l'impact Android.
- Choix du fournisseur d'IA côté web (sélecteur dans le profil, en-tête `X-AI-Provider`).
- Minuteur basé sur `estimatedDurationSeconds`.
- Navigation mobile (menu burger sous 768 px).
- Bouton « Terminer la session » dans le web (`/end`) et état ABANDONED.
- SDK Anthropic officiel, modèle plus récent configurable, réponses en streaming (SSE) pour le feedback.
- Mot de passe oublié (le lien est mort aujourd'hui) ; validation de la robustesse du mot de passe.
- Adaptateur de persistance PostgreSQL (démonstration de l'hexagone) et migration Firestore vers SQL.
- Internationalisation (FR/EN) du web.
- Sécurité : limitation de débit sur `/auth/login` et `/auth/register`, vérification du rôle en base (une rétrogradation ne vaut qu'à l'expiration du jeton), HSTS sur le proxy TLS, page 413 de nginx en JSON.
- Contraste WCAG AA (D-031) : éclaircir `#475569` et `#6c757d`, assombrir le bleu des boutons et des liens, puis régénérer les références de parité.
- Suppression de `legacy/`, sur décision (D-032 : archive pour la 2.0).

---

## 13. Registre des décisions

| Date | Réf. | Décision | Statut |
|---|---|---|---|
| 2026-12-06 | D-001 | Renommer `backend/` (JEE) en `legacy/` ; nouveaux dossiers `backend/` et `web/` | ✅ Fait |
| 2026-12-06 | D-002 | ADR-01 à ADR-15 adoptés comme base de travail | 🟡 Proposé, à valider |
| 2026-12-06 | D-003 | Parité stricte du contrat Android, ajouts uniquement (P1) | 🟡 Proposé, à valider |
| 2026-12-06 | D-004 | Le web passe au parcours adaptatif (ADR-12, E1) | 🟡 Proposé, à valider |
| 2026-12-06 | D-005 | Écarts E1 à E10 (§7.10) | 🟡 Proposé, à valider |
| 2026-12-06 | D-006 | Versions du backend figées : Java 21 (Temurin 21.0.11), Maven 3.9.14, Spring Boot 4.2.0 (Jackson 3), firebase-admin 9.12.0, JJWT 0.13.0, PDFBox 3.0.8, springdoc 3.2.1, ArchUnit 1.5.1, JaCoCo 0.8.16. Web : en phase 5 | ✅ Fait (backend) |
| 2026-12-06 | D-007 | Le domaine et l'application n'utilisent aucun framework (ni Spring ni Lombok) ; les services sont déclarés en `@Bean` dans le bootstrap. Vérifié par ArchUnit | ✅ Fait |
| 2026-12-06 | D-008 | A15 corrigé : une erreur d'IA donne 503 aussi depuis les tâches parallèles | ✅ Fait |
| 2026-12-06 | D-009 | Rôle inconnu à la création d'un compte admin ramené à `USER` (le legacy stockait la valeur en majuscules telle quelle) | 🟡 Proposé, à valider |
| 2026-12-06 | D-010 | Émulateur Firestore : seulement `setEmulatorHost`, jamais `NoCredentials` en plus (le couple casse la connexion gRPC : « First received frame was not SETTINGS ») | ✅ Fait |
| 2026-12-06 | D-011 | Asymétrie des erreurs IA conservée : Claude propage les erreurs de transport (503) et `analyzeCv` illisible donne 502 ; Ollama absorbe tout et renvoie les replis ; `ping` des deux fournisseurs renvoie `false` sans lever, y compris sans clé Claude | ✅ Fait |
| 2026-12-06 | D-012 | Prompts générés depuis le legacy et figés par un test de parité sur instantanés (`src/test/resources/legacy-prompts`) | ✅ Fait |
| 2026-12-06 | D-013 | Erreurs REST : profil d'erreur par endpoint déclaré par annotation `@LegacyErrors`, traduit par un seul `LegacyErrorTranslator` (table §6.4) ; les contrôleurs ne font aucun `try/catch` | ✅ Fait |
| 2026-12-06 | D-014 | Règles d'accès exactes : seul `/api/session/answer` est protégé sous `/api/session/` et tout chemin inconnu reste public pour répondre 404 comme le legacy (A6), jamais 401 qui déconnecterait Android. Un test vérifie que chaque endpoint mappé est protégé | ✅ Fait |
| 2026-12-06 | D-015 | `/api/metrics` expose le registre Micrometer : métriques `ai_*` identiques au legacy (noms, labels, buckets), métriques JVM sous les noms Micrometer (`jvm_memory_used_bytes`…) ; panneaux JVM de Grafana adaptés en phase 7. Tomcat écrit `Content-Type` sans espaces (`text/plain;version=0.0.4;charset=utf-8`), sans effet pour Prometheus | 🟡 Proposé, à valider |
| 2026-12-06 | D-016 | JSON illisible : 400 `{"error":"Malformed JSON request"}` (le legacy répondait une page d'erreur du serveur d'applications) | 🟡 Proposé, à valider |
| 2026-12-06 | D-017 | springdoc désactivé en production ; `OpenApiContractTest` génère et fige `backend/docs/openapi.yaml` (`-Dopenapi.update=true` pour le régénérer) | ✅ Fait |
| 2026-12-06 | D-018 | Jeton Bearer prioritaire sur le cookie (ADR-05 ; le legacy lisait d'abord le cookie, sans effet pour Android qui n'en envoie pas). Paramètres d'historique tolérants comme le legacy (`size` hors [1, 100] → 10, `page` négative → 0) | ✅ Fait |
| 2026-12-06 | D-019 | Versions du web figées (`--save-exact`) : Node 22, React 19.3.1, React Router 8.5.3, TanStack Query 5.108.6, Vite 8.4.1, TypeScript **5.9.3** (la 7 n'est pas encore prise en charge par openapi-typescript ni typescript-eslint), ESLint **9.39** (jsx-a11y ne prend pas en charge la 10), Vitest 5.1.2, MSW 3.0.9, Playwright 1.65.2, chart.js 4.6.3, bootstrap-icons 1.13.2, `@fontsource` 5.3.1 | ✅ Fait |
| 2026-12-06 | D-020 | `reboot.css` et `utilities.css` extraits mécaniquement de Bootstrap 5.3.0, la version du legacy (`web/scripts/extract-bootstrap.mjs`, variables `--bs-*` résolues), plutôt que mesurés avec `getComputedStyle` ; la mesure sur le legacy reste le contrôle final (captures, phase 8) | ✅ Fait |
| 2026-12-06 | D-021 | Toutes les feuilles sont chargées globalement par la SPA. Seul conflit relevé : `.mini-bar` de `session.css`, limité à `.session-mf-shell` (même cascade sur la page de session, aucune fuite ailleurs) ; `:root` déplacé dans `tokens.css` | ✅ Fait |
| 2026-12-06 | D-022 | Types TypeScript générés avec `--properties-required-by-default` : le backend sérialise toujours tous les champs (null possibles), springdoc ne marque pas les champs des `record` comme requis. La CI vérifie que `schema.d.ts` suit `openapi.yaml` | ✅ Fait |
| 2026-12-06 | D-023 | nginx : CSP stricte (`'self'` partout, sans `unsafe-inline` ni `data:` pour les polices ; Vite ne met donc jamais les polices en ligne), redirections relatives (`absolute_redirect off`), image non root sur 8080, service worker MSW retiré de l'image | ✅ Fait |
| 2026-12-06 | D-024 | Session : l'envoi est bloqué pendant l'appel, pendant l'affichage du feedback et pendant les 500 ms avant la question suivante, comme `sendBtn.disabled` dans `session.js` ; Ctrl+Entrée suit la même règle (le legacy ne la bloquait pas, ce qui pouvait renvoyer une réponse sur la question précédente) | ✅ Fait |
| 2026-12-06 | D-025 | API simulée en mémoire (`web/src/mocks` : utilisateurs, sessions, questions, feedbacks, admin) pour Vitest, Playwright et `npm run dev:mock` ; règles simplifiées et déterministes, contrat identique à `openapi.yaml` | ✅ Fait |
| 2026-12-06 | D-026 | Chart.js chargé à la demande par `ChartCanvas` (chunk séparé de 216 ko) : le bundle principal passe de 633 à 419 ko | ✅ Fait |
| 2026-12-06 | D-027 | Éléments cliquables non natifs du legacy (cartes du setup, puces de poste, zone de dépôt, lignes du détail des résultats) : même DOM et mêmes classes, plus `role="button"`, `tabIndex` et activation au clavier. Le lien de tri JSF « User ID » devient un `<button>` (`aria-sort` sur l'en-tête). Confirmations de suppression par `window.confirm`, textes du legacy | ✅ Fait |
| 2026-12-06 | D-028 | Anneau du minuteur (A16) laissé identique au legacy en attendant les captures comparées ; correction proposée ensuite : `fill: none` et épaisseur de trait | ✅ Décidé le 2026-12-07 : corrigé (écart assumé E11), voir §7.10 |
| 2026-12-06 | D-029 | Stack `infra/` : le jeton de `/api/metrics` vient de `METRICS_TOKEN` (écrit dans un fichier au démarrage de Prometheus), donc plus de `metrics_token.txt` à synchroniser ; mot de passe Grafana dans `.env` (`GRAFANA_ADMIN_PASSWORD`, obligatoire) ; plugin `grafana-image-renderer` retiré (inutilisé) ; Prometheus, Grafana et Ollama publiés sur `127.0.0.1` seulement (backend 8080 et web 8081 sur toutes les interfaces, pour Android) ; `AI_PROVIDER` vaut `ollama` par défaut et `ANTHROPIC_API_KEY` devient facultatif (le compose legacy imposait `claude` et la clé) ; volume des modèles Ollama partagé avec le legacy (`interview-ai-ollama-models`), volumes Prometheus et Grafana nouveaux | ✅ Validé le 2026-12-07 tel quel |
| 2026-12-06 | D-030 | `docker-compose.emulator.yml` ajouté (hors §8.2) pour essayer la stack et vérifier Grafana sans compte de service ni base réelle | ✅ Fait |
| 2026-12-06 | D-031 | Contraste (WCAG AA, rapport 4,5) : le texte atténué `#475569` (2,3 à 2,5), `#6c757d` (3,8 à 4,1), le texte blanc sur `#3b82f6` (3,7) et les liens `#0d6efd` (3,9) du design system échouent. Non corrigé pour respecter P4 ; correction proposée après les captures comparées : éclaircir les deux gris et assombrir le bleu des boutons. Le test `a11y.spec.ts` exclut cette règle ; `A11Y_CONTRAST=1` la réactive | ✅ Décidé le 2026-12-07 : reporté après la 2.0 (design identique au legacy, références de parité valides) ; backlog §12 |

| 2026-12-07 | D-032 | Fin de migration : (a) créer le tag `v2.0.0` avant ou après la recette Android §9.3 et l'analyse des dépendances Java ; (b) sort de `legacy/` : archive en lecture seule dans le dépôt (état actuel, recommandé tant qu'Android et la recette de parité s'y réfèrent) ou suppression ultérieure (l'historique Git le garde) | ✅ Décidé le 2026-12-07 : `legacy/` reste en archive lecture seule ; tag `v2.0.0` après la recette Android §9.3 et l analyse des dépendances Java |

> Format : une ligne par décision. Statuts : 🟡 proposé, ✅ validé ou fait, ❌ rejeté, ⏳ à prendre.

---

## 14. Journal d'avancement

| Date | Phase | Fait | Prochaine étape |
|---|---|---|---|
| 2026-12-06 | 0 | Analyse complète du legacy (backend, JSF, JS, CSS) et du client Android ; renommage en `legacy/` ; création de `backend/` et `web/` ; rédaction de ce plan | Valider D-002 à D-005, figer les versions, capturer les références de parité |
| 2026-12-06 | 1 et 2 | Squelette Maven (8 modules), bootstrap Spring Boot 4.2 avec configuration validée, ArchUnit, Dockerfile et CI. Domaine, 19 ports entrants, ports sortants, 10 services et 54 tests au vert (`mvn verify`) | Phase 3 : adaptateurs security, firestore, pdf et IA, puis `UseCaseConfig` |
| 2026-12-06 | 3 | Adaptateurs security (JJWT, BCrypt + SHA-256 legacy), firestore (5 repositories, IT sur émulateur), pdf (PDFBox) et IA (Claude, Ollama, prompts identiques, replis, métriques). Câblage complet `AdapterConfig` / `UseCaseConfig`. 106 tests au vert | Phase 4 : adaptateur REST (24 endpoints, DTO `formatted*`), filtre JWT, admin 403, cookie et en-tête CSRF |
| 2026-12-06 | 4 | Adaptateur REST : 29 DTO `record` (`formatted*`), 26 opérations (24 legacy + W1 et W2), traduction des erreurs §6.4 par profil, Spring Security sans état (Bearer puis cookie, 401/403 du legacy chemin par chemin, CSRF par en-tête), `/api/metrics`, `/api/benchmark/ai`, `docs/openapi.yaml` figé. Test de bout en bout sur émulateur Firestore et faux Ollama. `mvn verify` : 151 tests au vert | Harnais de parité §9.2 (legacy + WireMock sur le même émulateur, références de phase 0) et recette Android §9.3 ; valider D-015 et D-016 ; puis phase 5 (squelette web) |
| 2026-12-06 | 5 | Squelette web : Vite 8, React 19, TypeScript strict, ESLint, Prettier, Vitest + MSW, Playwright. Styles du legacy (tokens, `main`, `auth`, `session`) et extraits exacts de Bootstrap 5.3.0 ; client HTTP §7.8, types générés depuis `openapi.yaml`, session courante, gardes, routeur §7.3, layouts, page d'erreur, Login et Register. Dockerfile nginx (CSP stricte) et CI `web.yml`. 19 tests Vitest et 3 E2E au vert | Phase 6 : pages (Dashboard, Setup, Session, Results, History, Progress, Profile, Admin) ; captures comparées quand le legacy tournera |
| 2026-12-06 | 6 | Pages web : Dashboard (W1, graphique chronologique), Setup (passerelle, CV avec repli, 5 étapes), Session adaptative (minuteur, micro, feedback, reprise, fin), Results (E2 à E4), History paginé, Progress, Profile, Admin Dashboard et Admin Users. API simulée complète (MSW), Chart.js chargé à la demande. 46 tests Vitest et 5 E2E au vert ; bug d'envoi pendant la transition corrigé (D-024) | Captures comparées au legacy (phases 5 et 6), harnais de parité §9.2 et recette Android §9.3 ; décider D-028 ; puis phase 7 (infrastructure) |
| 2026-12-06 | 7 | `infra/` : `docker-compose.yml` (ollama, ollama-pull, backend 8080, web 8081, prometheus, grafana), `.env.example`, surcharge émulateur Firestore, Prometheus (jeton issu de `METRICS_TOKEN`), Grafana provisionné (dashboard legacy, 3 requêtes JVM adaptées à Micrometer), `HEALTHCHECK` du backend, `infra/README.md`. Stack construite et exécutée avec émulateur et faux Ollama : parcours d'API par nginx, cible Prometheus `up`, 19 requêtes Grafana avec données (par fournisseur, opération, erreurs) | Essai avec le vrai compte de service Firebase ; valider D-029 ; harnais de parité §9.2, recette Android §9.3 et captures comparées (phase 8) |
| 2026-12-06 | 8 (partielle) | Accessibilité : `a11y.spec.ts` (axe-core, 18 états d'écran), zéro violation critique, contraste à décider (D-031). Revue de sécurité sur la stack réelle (IDOR, rôles, JWT forgés, cookie, CSRF, upload, fuites, journaux) sans anomalie bloquante. Performance : p95 hors IA ≤ 62 ms, parallélisme confirmé (2,07 s pour 3 appels d'1 s). `npm audit` à 0 et ajouté à la CI ; Playwright limité à 3 workers (le serveur Vite de développement saturait). Non fait : analyse des dépendances Java (Maven Central bloquait l'IP), captures comparées et harnais de parité (legacy à lancer), recette Android | Lancer le legacy sur l'émulateur avec un faux Ollama pour le harnais §9.2 et les captures ; décider D-031 ; analyse Trivy ou dependency-check en CI ; recette Android §9.3 |
| 2026-12-06 | 8 (parité) | `infra/parity/` : legacy (Tomcat 10, faux compte de service) + nouveau backend + web + faux Ollama sur un même émulateur Firestore. 19 captures de référence du legacy (`web/e2e/parity/baseline/`), 13 tests de comparaison verts à 1 % ; bug de parité corrigé (en-tête des pages Progress et Setup). Harnais d'API `contract.mjs` : 83 cas, 0 écart. Vitest (46), lint, format et `tsc` au vert | Recette Android §9.3 ; analyse des dépendances Java en CI ; décider D-028, D-029, D-031 ; puis phase 9 |
| 2026-12-07 | 9 (bascule) | README racine réécrit (architecture hexagonale, démarrage par `infra/`, structure), `RELEASE_NOTES.md` (E1 à E10, correctifs A, limites), README de `backend/` et `web/` mis à jour ; `legacy/` laissé intact et présenté comme archive. Tag non créé | Décider D-032 (tag `v2.0.0`, sort de `legacy/`), puis D-028, D-029, D-031 ; recette Android §9.3 ; analyse des dépendances Java en CI |
