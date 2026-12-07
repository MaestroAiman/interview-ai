# InterviewAI 2.0.0 : notes de version

Migration de l'application Jakarta EE (JSF, JAX-RS, CDI) vers **Spring Boot en architecture hexagonale** et **React + TypeScript**. Le contrat d'API de l'application Android est inchangé : même adresse (`/interview-ai/api`), même port (8080), mêmes champs, mêmes codes de statut. Détail et décisions : [MIGRATION_PLAN.md](MIGRATION_PLAN.md).

## Ce qui change

- **Backend** (`backend/`) : Spring Boot 4.2, Java 21, 8 modules Maven (domaine et application en Java pur, adaptateurs REST, Firestore, IA, PDF et sécurité), règles d'architecture vérifiées par ArchUnit. Contrat figé dans `backend/docs/openapi.yaml`.
- **Web** (`web/`) : React 19, TypeScript strict, CSS vanilla reprenant le design system du legacy. Toutes les pages sont portées. Servi par nginx, qui relaie l'API sur la même origine.
- **Infrastructure** (`infra/`) : une seule commande lance backend, web, Ollama, Prometheus et Grafana. Le tableau de bord Grafana et les métriques d'IA (`ai_*`) gardent leurs noms.
- **Jetons compatibles** : les mots de passe (BCrypt) et les JWT du legacy restent valides avec le même `JWT_SECRET`.
- **Qualité** : 151 tests backend, 46 tests Vitest, tests Playwright, contrôle d'accessibilité axe-core (WCAG 2 A et AA), `npm audit` à zéro vulnérabilité.
- **Recette de parité** : 19 captures du legacy comparées au nouveau web (1 % de tolérance) et 83 appels d'API rejoués sur les deux backends, sans écart de statut ni de corps (`infra/parity/`).

## Écarts assumés par rapport au web du legacy

| | Écart | Raison |
|---|---|---|
| E1 | Le web utilise le parcours **adaptatif** (`/sessions/*`) | Même parcours qu'Android, feedback plus riche |
| E2 | Troisième critère affiché : **Depth** quand le sentiment n'est pas calculé | La barre affichait toujours 0 |
| E3 | Texte de la question dans le détail des résultats | Le legacy n'affichait que « Question N » |
| E4 | Carte de synthèse de session sur la page de résultats | Donnée déjà produite et stockée |
| E5 | Graphique du tableau de bord dans l'ordre chronologique | Corrige A9 |
| E6 | Erreurs de validation affichées dans la page | Plus d'`alert()` |
| E7 | La réponse saisie est restaurée après un échec d'envoi | Le legacy la perdait |
| E8 | Historique paginé (20 par page) | L'API pagine |
| E9 | Dates lisibles | Lisibilité |
| E10 | Résultats réservés au propriétaire de la session (administrateurs exceptés) | Corrige A2 |
| E11 | Anneau du minuteur de session visible | Corrige A16 (disque noir) |

## Correctifs par rapport au legacy

- **A1, A2** : contrôle de propriété de la session sur la réponse du parcours classique et sur les résultats.
- **A3** : le fournisseur d'IA demandé (`X-AI-Provider`) est respecté aussi pour le feedback détaillé et la question suivante.
- **A7** : les nombres sont toujours formatés à la façon américaine (`7.5`), quelle que soit la locale du serveur.
- **A8** : le calcul de la série de jours consécutifs utilise le fuseau du navigateur (`?tz=`), Europe/Paris par défaut.
- **A11** : le cookie est accepté partout où l'en-tête `Authorization` l'est (administration, benchmark, santé).
- **A15** : une erreur d'IA dans une tâche parallèle donne 503, comme en séquentiel (c'était 500).
- Rôle inconnu à la création d'un compte par un administrateur : ramené à `USER` (D-009).

## Comportements du legacy conservés à l'identique

Pour ne pas changer le comportement d'Android : codes 403 (et non 401) sur les endpoints d'administration sans jeton, 500 sur la mise à jour d'un utilisateur inconnu (A10), feedbacks et réponses dans l'ordre de Firestore (A14), `POST /auth/register` qui accepte des champs vides, anneau du minuteur de session noir (A16, corrigé finalement : voir E11).

## Mise à jour depuis la version JEE

1. Garder le `JWT_SECRET` de l'ancienne version pour que les sessions ouvertes restent valides.
2. Arrêter la stack de `legacy/` (elle publie aussi le port 8080).
3. Suivre le démarrage rapide du [README](README.md) : `infra/docker-compose.yml`. Le volume des modèles Ollama (`interview-ai-ollama-models`) est partagé : n'utilisez pas `docker compose down -v`.

## Limites connues

- Recette sur appareil Android (§9.3 du plan) non faite : seul le contrat d'API a été comparé au legacy.
- Analyse des dépendances Java à lancer en CI.
- Contraste des couleurs : le design system du legacy ne respecte pas le rapport 4,5 de WCAG AA à certains endroits (D-031, non corrigé pour garder le design à l'identique).
- Pas de limitation de débit sur la connexion, le rôle d'un jeton reste valable 24 h après une rétrogradation, pas de HSTS (à poser sur le proxy TLS) : hérités du legacy, au backlog (§12 du plan).
