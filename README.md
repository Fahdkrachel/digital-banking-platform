# K-Bank — Plateforme bancaire à microservices

![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.2-6DB33F?logo=springboot)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2024.0.0-6DB33F?logo=spring)
![Axon Framework](https://img.shields.io/badge/Axon%20Framework-4.10.3-1ba1e2)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL%2016-pgvector-4169E1?logo=postgresql)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)
![SonarQube Cloud](https://img.shields.io/badge/SonarQube-Cloud-4E9BCD?logo=sonarqubecloud)

**K-Bank** est un projet pédagogique de banque numérique fictive conçu selon une architecture microservices événementielle (**CQRS + Event Sourcing**). Il illustre la construction d’un backend Java modulaire composé de services autonomes communiquant via **REST synchrone (OpenFeign / RestClient)** et **événements asynchrones (Axon Server)**, sécurisé  et enrichi d’un **agent RAG + serveur MCP** capable de répondre à partir des documents de référence et des données métier en lecture seule.

> [!IMPORTANT]
> Ce projet est purement pédagogique : il ne se connecte à aucune vraie banque et **ne doit jamais traiter de données bancaires réelles**.

> [!NOTE]
> 📄 **Rapport de projet complet (PDF — 32 pages)** : [Consulter le rapport technique & d'architecture logicielle](docs/K-Bank-Rapport-Projet.pdf)  
> *Réalisé par **Fahd KRACHEL** & **Abdelhadi OMARI** — Encadré par **Pr. Mohamed YOUSSFI** (ENSET Mohammedia, Université Hassan II de Casablanca — Décembre 2026).*

---

## Table des matières

- [Périmètre du dépôt](#périmètre-du-dépôt)
- [Architecture générale](#architecture-générale)
- [Services applicatifs & Bases de données](#services-applicatifs--bases-de-données)
- [Communication, CQRS & Résilience](#communication-cqrs--résilience)
- [Agent RAG & Serveur MCP](#agent-rag--serveur-mcp)
- [Sécurité & Rôles](#sécurité--rôles)
- [Démarrage de la plateforme (Guide complet)](#démarrage-de-la-plateforme-guide-complet)
- [Documentation API (Swagger / OpenAPI)](#documentation-api-swagger--openapi)
- [CI/CD & Qualité (GitHub Actions + SonarQube)](#cicd--qualité-github-actions--sonarqube)
- [Captures d'écran & Ressources](#captures-décran--ressources)
- [Organisation du dépôt Maven](#organisation-du-dépôt-maven)

---

## Architecture générale

![Architecture générale K-Bank](docs/architecture/K-Bank-Architecture.jpg)

### Interface client Angular

Le dépôt contient une interface web Angular dédiée au client dans `client-web/`. Elle passe par l'API Gateway (`localhost:8090`) et propose une connexion JWT, un tableau de bord, la consultation des comptes et transactions, la création d'un virement et l'accès à l'assistant RAG. L’assistant offre un mode vocal de démonstration avec les API vocales du navigateur (reconnaissance de la question, appel RAG existant, lecture de la réponse). Ce mode fonctionne par tours de parole et n’utilise pas WebRTC. Le proxy Angular local relaie les requêtes `/api` vers la Gateway.

Pour la lancer dans un terminal séparé, après avoir démarré la Gateway et les microservices nécessaires :

```powershell
cd client-web
npm install
npm start
```

Ouvrir ensuite `http://localhost:4200`. Le compte client de démonstration doit déjà exister dans `auth-service` et être associé à des comptes dans `account-service`. La liaison stricte entre l'identité JWT et les comptes retournés reste à compléter côté backend.

>


---

## Services applicatifs & Bases de données

| Service | Port | Base PostgreSQL | Responsabilité principale | API principales |
|---|---:|---|---|---|
| `config-server` | `8888` | — | Configuration centralisée (profil `native` sur `infrastructure/config-repo`) | `/actuator/health` |
| `eureka-server` | `8761` | — | Annuaire de découverte des services | Dashboard `/` |
| `api-gateway` | `8090` | — | Routage `lb://...`, validation JWT, agrégation Swagger/OpenAPI | `/swagger-ui.html`, `/api/**` |
| `auth-service` | `8087` | `kbank_auth` | Inscription, authentification, émission JWT & jetons techniques internes | `/api/auth/register`, `/api/auth/login`, `/api/auth/service-token`, `/api/auth/users` |
| `account-service` | `8081` | `kbank_accounts` | Clients, comptes (`ESS`, `PRE`, `PRO`, `EPA`), cartes, plafonds, soldes et mouvements | `/api/customers/**`, `/api/accounts/**`, `/api/movements/**` |
| `transaction-service` | `8082` | `kbank_transactions` | Création/suivi des transactions, commandes Axon, projections, réclamations et audit | `/api/transactions/**`, `/api/complaints/**`, `/api/audit/**` |
| `fees-fx-service` | `8083` | `kbank_fees_fx` | Calcul des frais (`REG-010`), conversion de devises (`REG-011`) et commissions carte (`REG-012`) | `/api/fees/calculate`, `/api/fx/convert` |
| `kguard-service` | `8084` | `kbank_kguard` | Scoring de risque (`0-29` normal, `30-69` auth+, `70-100` retenue), signaux de fraude et revue humaine | `/api/risks/**` |
| `notification-service` | `8085` | `kbank_notifications` | Historique et envoi des notifications (e-mails SMTP sur événements métier) | `/api/notifications/**` |
| `rag-agent-service` | `8086` | `kbank_rag` | Ingestion PDF, recherche hybride (`pgvector`), réponses sourcées et outils métier | `/api/rag/ingest`, `/api/rag/ask`, `/mcp/**` |

---

## Communication, CQRS & Résilience

### Appels synchrones (OpenFeign + Resilience4j)
Lors de la création d'une transaction, `transaction-service` interroge de manière synchrone `account-service`, `fees-fx-service` et `kguard-service` via **OpenFeign** (timeouts configurés à `3000 ms` en connexion et `5000 ms` en lecture). **Resilience4j** protège les consultations (`accountQueries`, `feesQueries`) par des circuit breakers (`sliding-window-size=10`, seuil d'échec `50%`, attente `10s` en état ouvert).

### Commandes et événements (Axon Framework + Axon Server)
1. `transaction-service` envoie des commandes vers `TransactionAggregate` via `CommandGateway`.
2. L'agrégat valide les transitions d'état et publie des événements (`Created`, `Completed`, `Failed`, `Reversed`, etc.) stockés et distribués par **Axon Server**.
3. Les projections de lecture (`transaction-service`), les mouvements de comptes (`account-service`), la surveillance (`kguard-service`) et les notifications e-mail (`notification-service`) réagissent de manière **asynchrone**.

---

## Agent RAG & Serveur MCP

`rag-agent-service` combine la base documentaire K-Bank avec des consultations temps réel en lecture seule :
1. **Ingestion PDF** : `PDFBox` extrait texte, pages et lignes de tableaux de `Knowledge_Base.pdf` en chunks avec chevauchement (description d'images optionnelle si un fournisseur vision est configuré).
2. **Embeddings locaux** : `multilingual-e5-small-v1` via **ONNX Runtime / DJL** (vecteurs de `384` dimensions, préfixes `passage: ` et `query: `).
3. **Retrieval hybride** : `KnowledgeStore` (JDBC + `pgvector`) et `HybridSearchService` combinent références exactes, recherche lexicale PostgreSQL, similarité vectorielle et tableaux.
4. **Génération sourcée** : `RagService` interroge un LLM compatible OpenAI (Groq par défaut) et impose la citation du document et de la page.
5. **Outils métier (`BankTools`) & MCP** : 7 outils en lecture/calcul (compte, transaction, historique, risque, notification, frais, conversion) protégés par Resilience4j et exposés également via **Spring AI MCP Server** (`/mcp/messages`). Aucune action d'écriture ou irréversible n'est exposée à l'agent.

---

## Sécurité & Rôles

- `auth-service` hache les mots de passe avec **BCrypt** (`DaoAuthenticationProvider`) et signe les JWT en **HMAC-SHA256** (`JwtTokenService`, émetteur `kbank-auth`, durée de vie `60 min`).
- **Rôles applicatifs** : `CLIENT`, `ADMIN`, `CONSEILLER`, `OPERATIONS`, `ANTIFRAUDE`, `RECLAMATIONS`, `AUDITEUR`.
- **Communications internes** : les services (`transaction-service`, `rag-agent-service`, `notification-service`) obtiennent un jeton technique (rôle `SERVICE`) via `/api/auth/service-token` à l'aide de `INTERNAL_SERVICE_ID` et `INTERNAL_SERVICE_SECRET`.
- **Limites connues** : le contrôle d'accès par rôle (RBAC) est en place, mais le filtrage fin par propriétaire (un client limité à ses propres comptes) et par agence reste à implémenter dans ce prototype pédagogique.

---

## Démarrage de la plateforme (Guide complet)

### Prérequis
- **Java 21** (JDK 21)
- **Maven 3.9+**
- **Docker** et **Docker Compose**
- Un IDE (**IntelliJ IDEA**) 
- *(Optionnel pour le RAG cloud)* Une clé API **Groq** ou compatible OpenAI (`LLM_API_KEY`)
- *(Optionnel pour les e-mails)* Un serveur SMTP (Gmail App Password, Mailpit ou Brevo)

---

### Étape 1 — Configurer le fichier `.env`

À la racine du projet (`K-Bank/.env`), créez un fichier `.env` (non versionné) contenant les variables ci-dessous :

```properties
# Base de données PostgreSQL
POSTGRES_USER=kbank
POSTGRES_PASSWORD=votre_mot_de_passe_postgres

# Sécurité JWT (clé Base64 d'au moins 32 octets décodés)
# Exemple pour en générer une : openssl rand -base64 32
JWT_SECRET_BASE64=votre_cle_secrete_base64_min_32_octets

# Authentification technique inter-services
INTERNAL_SERVICE_ID=kbank-internal
INTERNAL_SERVICE_SECRET=votre_secret_interne

# Compte administrateur initial (auth-service)
AUTH_BOOTSTRAP_ADMIN_EMAIL=admin@kbank.local
AUTH_BOOTSTRAP_ADMIN_PASSWORD=AdminPassword123!

# Notifications SMTP (ex. Gmail, Mailpit ou Brevo)
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=votre_email@gmail.com
MAIL_PASSWORD=votre_mot_de_passe_application
NOTIFICATION_FROM=no-reply@kbank.local

# Agent RAG (Groq / API compatible OpenAI)
LLM_API_KEY=votre_cle_api_llm
LLM_BASE_URL=https://api.groq.com/openai/v1
LLM_MODEL=qwen/qwen3.8-27b
RAG_CLOUD_ENABLED=true
E5_MODEL_DIR=rag-agent-service/models/multilingual-e5-small
```

> [!TIP]
> Pour générer `JWT_SECRET_BASE64` rapidement :
> - **Linux / macOS / Git Bash** : `openssl rand -base64 32`
> - **PowerShell** : `[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))`

---

### Étape 2 — Démarrer l'infrastructure Docker (PostgreSQL + Axon Server)

Depuis la racine `K-Bank/` :

```bash
docker compose up -d
```

Cela démarre :
- **PostgreSQL 16 + pgvector** (`pgvector/pgvector:pg16`) sur le port `5432` (avec la base initiale `kbank_accounts`)
- **Axon Server** (`axoniq/axonserver:latest`) sur les ports `8024` (console web) et `8124` (gRPC)

Vérifiez que les conteneurs sont actifs :
```bash
docker compose ps
```

---

### Étape 3 — Créer les bases de données PostgreSQL des services

Chaque microservice utilise sa propre base logique sur l'instance PostgreSQL Docker. Créez les bases manquantes (remplacez `kbank-postgres-1` par le nom réel de votre conteneur PostgreSQL retourné par `docker compose ps`) :

```bash
docker exec -it <nom_conteneur_postgres> createdb -U kbank kbank_auth
docker exec -it <nom_conteneur_postgres> createdb -U kbank kbank_fees_fx
docker exec -it <nom_conteneur_postgres> createdb -U kbank kbank_transactions
docker exec -it <nom_conteneur_postgres> createdb -U kbank kbank_kguard
docker exec -it <nom_conteneur_postgres> createdb -U kbank kbank_notifications
docker exec -it <nom_conteneur_postgres> createdb -U kbank kbank_rag
```

Activez l'extension `vector` dans `kbank_rag` (si elle n'est pas déjà créée au démarrage par `KnowledgeStore`) :
```bash
docker exec -it <nom_conteneur_postgres> psql -U kbank -d kbank_rag -c "CREATE EXTENSION IF NOT EXISTS vector;"
```

---

### Étape 4 — Compiler le projet Maven multi-module

```bash
mvn clean install -DskipTests
```
*(Ou `mvn -B verify` pour exécuter également la suite de tests.)*

---

### Étape 5 — Lancer les services Spring Boot dans le bon ordre

Démarrez les services dans l'ordre suivant (depuis IntelliJ IDEA via les classes `@SpringBootApplication`, ou chacun dans un terminal dédié) :

1. **Config Server** (`:8888`)
   ```bash
   mvn spring-boot:run -pl infrastructure/config-server
   ```
2. **Eureka Server** (`:8761`)
   ```bash
   mvn spring-boot:run -pl infrastructure/eureka-server
   ```
3. **Auth Service** (`:8087`)
   ```bash
   mvn spring-boot:run -pl auth-service
   ```
4. **Microservices métier** *(peuvent être lancés en parallèle)* :
   ```bash
   mvn spring-boot:run -pl account-service
   mvn spring-boot:run -pl fees-fx-service
   mvn spring-boot:run -pl kguard-service
   mvn spring-boot:run -pl transaction-service
   mvn spring-boot:run -pl notification-service
   mvn spring-boot:run -pl rag-agent-service
   ```
5. **API Gateway** (`:8090`)
   ```bash
   mvn spring-boot:run -pl infrastructure/api-gateway
   ```

---

### Étape 6 — Vérifier le bon fonctionnement

| Interface / Endpoint | URL locale | Rôle |
|---|---|---|
| **Eureka Dashboard** | http://localhost:8761 | Vérifier que tous les services sont enregistrés (`UP`) |
| **Axon Server Console** | http://localhost:8024 | Inspecter les commandes, événements et l'Event Store |
| **Swagger UI (Gateway)** | http://localhost:8090/swagger-ui.html | Tester l'ensemble des API centralisées |

#### Test rapide d'authentification via la Gateway (`:8090`)
1. **Connexion** (`POST http://localhost:8090/api/auth/login`) avec le compte admin initial ou un utilisateur inscrit via `/api/auth/register`.
2. Copiez le token JWT retourné et ajoutez l'en-tête sur vos requêtes protégées :
   ```http
   Authorization: Bearer <votre_jwt>
   ```
   *(Dans Swagger UI, utilisez le bouton **Authorize** pour coller le JWT.)*

---

## Documentation API (Swagger / OpenAPI)

- **Interface centralisée (API Gateway)** : [http://localhost:8090/swagger-ui.html](http://localhost:8090/swagger-ui.html)
- **OpenAPI par service** : accessibles via `/v3/api-docs/<service-name>` sur la Gateway ou directement sur `/swagger-ui.html` de chaque microservice (`8081` à `8087`).

---

## CI/CD & Qualité (GitHub Actions + SonarQube)

Le workflow `.github/workflows/ci.yml` s'exécute sur chaque `push` et `pull_request` :
- Provisionne un service Docker `pgvector/pgvector:pg16` et crée les bases de test (`kbank_fees_fx`, `kbank_transactions`, `kbank_kguard`, `kbank_notifications`, `kbank_rag`).
- Exécute `mvn -B verify` avec Java 21.
- Lance l'analyse **SonarQube Cloud** (`Fahdkrachel_digital-banking-platform`) via `SONAR_TOKEN`.

---

## Captures d'écran & Aperçu visuel

Les captures ci-dessous illustrent l'interface client Angular ainsi que le fonctionnement complet du backend (stockées dans `docs/screenshots/`).

### 1. Démo de l'interface client Angular (`localhost:4200`)

#### Page de connexion — Espace Client
![Connexion Espace Client Angular](docs/screenshots/angular-login.jpg)
> Écran d'authentification de l'espace client Angular connecté à `auth-service` via l'API Gateway (JWT).

#### Vue d'ensemble du tableau de bord (`/app/overview`)
![Vue d'ensemble Angular](docs/screenshots/angular-overview.jpg)
> Synthèse de la situation client : solde disponible total (`MAD`), nombre de comptes actifs, opérations récentes, aperçu des comptes et actions rapides (virement, consultation, Assistant K).

#### Détail des comptes (`/app/accounts`)
![Mes comptes Angular](docs/screenshots/angular-accounts.png)
> Consultation détaillée des comptes (`COMPTE PREMIUM`) : solde disponible, solde comptable, montant réservé, plafond de virement journalier et identifiant `ACC-...`.

#### Assistant K — Interface de l'agent IA (`/app/assistant`)
![Assistant K Présentation](docs/screenshots/angular-assistant-intro.png)
> Interface conversationnelle de **l'Assistant K** propulsée par `rag-agent-service`, avec suggestions de questions et rappel de son périmètre en lecture/information.

#### Assistant K — Réponse RAG sourcée (`Knowledge_Base.pdf`)
![Assistant K Réponse RAG sourcée](docs/screenshots/angular-assistant-rag.png)
> Démonstration du pipeline RAG : réponse structurée citant `[Knowledge_Base.pdf, page 5]`, affichage des sources consultées (`TABLE_ROW`, pertinence `100%`) et proposition d'interrogation ciblée d'un compte via l'outil métier.

---

### 2. Infrastructure, Découverte & Bus d'événements (Eureka & Axon Server)

#### Enregistrement des microservices dans Eureka
![Enregistrement des services dans Eureka](docs/screenshots/eurika%20enregistrement%20de%20tous%20les%20services%20.png)
> Vue du tableau de bord **Eureka Server** (`:8761`) confirmant que l'API Gateway et l'ensemble des microservices métier sont enregistrés et actifs (`UP`).

#### Tableau de bord Axon Server
![Dashboard Axon Server](docs/screenshots/dashbord%20axon%20server%20.png)
> Console d'administration **Axon Server** (`:8024`) affichant l'état du serveur, les connexions gRPC des services (`:8124`) et la supervision du bus de commandes et d'événements.

#### Vérification des événements dans l'Event Store Axon
![Vérification des événements dans Axon](docs/screenshots/verification%20des%20event%20en%20axon.png)
> Inspection des événements métier persistés dans **Axon Server** (Event Sourcing), permettant de tracer le cycle de vie complet des transactions.

---

### 3. API Gateway & Documentation Swagger / OpenAPI

#### Centralisation Swagger UI dans l'API Gateway
![Centralisation Swagger dans l'API Gateway](docs/screenshots/centralisation%20swager%20api%20dans%20gatway.png)
> Interface **Swagger UI** agrégée sur `http://localhost:8090/swagger-ui.html`, regroupant les définitions OpenAPI de tous les microservices derrière un point d'entrée unique.

#### Endpoints `account-service` (`:8081`)
![API account-service](docs/screenshots/api-account-service.png)
> Documentation OpenAPI des opérations de gestion des clients, comptes bancaires (`ESS`, `PRE`, `PRO`, `EPA`), cartes et mouvements.

#### Endpoints `transaction-service` (`:8082`)
![API transaction-service](docs/screenshots/API-TRANSACTION%20SERVICE%20.png)
> Documentation OpenAPI des opérations de création et suivi des transactions, gestion des réclamations et journal d'audit.

#### Endpoints `fees-fx-service` (`:8083`)
![API fees-fx-service](docs/screenshots/api-kbank_fees_fx%20service.png)
> Documentation OpenAPI du calcul des frais bancaires (`REG-010`), des taux de change (`REG-011`) et des commissions carte (`REG-012`).

#### Endpoints `kguard-service` (`:8084`)
![API kguard-service](docs/screenshots/api-K-Guard-service.png)
> Documentation OpenAPI du moteur antifraude **K-Guard** : évaluation du score de risque (`0-100`), alertes et revue humaine.

#### Endpoints `notification-service` (`:8085`)
![API notification-service](docs/screenshots/api-notification-service.png)
> Documentation OpenAPI de consultation et de suivi de l'historique des notifications envoyées aux clients.

#### Endpoints `rag-agent-service` (`:8086`)
![API rag-agent-service](docs/screenshots/api-rag-service.png)
> Documentation OpenAPI de l'agent IA : ingestion documentaire (`/api/rag/ingest`) et interrogation sourcée avec outils métier (`/api/rag/ask`).

---

### 4. Notifications E-mail

#### E-mail de notification reçu
![E-mail de notification reçu](docs/screenshots/email%20bien%20recu.jpeg)
> Preuve de réception d'un e-mail transactionnel envoyé automatiquement par `notification-service` via SMTP suite à un événement métier Axon.

---

### 5. CI/CD (GitHub Actions) & Qualité de code (SonarQube Cloud)

#### Pipeline GitHub Actions (`fees-fx-service`)
![Pipeline CI fees-fx-service](docs/screenshots/ci%20pour%20fees-fx-service.png)
> Exécution du workflow d'intégration continue : compilation Maven multi-module, tests avec PostgreSQL/pgvector et publication vers SonarQube.

#### Configuration SonarQube Cloud pour le projet complet
![Configuration SonarQube Cloud](docs/screenshots/configuration%20sonarQube%20cloud%20pour%20projet%20complet.png)
> Vue globale du projet `Fahdkrachel_digital-banking-platform` sur **SonarQube Cloud** (Quality Gate, couverture, dette technique et sécurité).

#### Analyse SonarQube du module `account-service`
![Analyse SonarQube account-service](docs/screenshots/analyse%20sonarQube%20pour%20account-service.png)
> Détail des métriques de qualité et de fiabilité obtenues pour le microservice `account-service`.

#### Paramétrage SonarQube & intégration CI / IntelliJ IDEA
![Configuration SonarQube](docs/screenshots/config%20sonareQube.png)
> Paramétrage général de l'instance et du projet SonarQube.

![Configuration du token Sonar pour GitHub Actions](docs/screenshots/configurations%20soanr%20token%20pour%20github%20acttions%20.png)
> Ajout du secret `SONAR_TOKEN` dans les paramètres GitHub Actions pour automatiser l'analyse à chaque `push` / `pull_request`.

![Génération de token SonarQube pour IntelliJ](docs/screenshots/SonarQube%20generation%20tocken%20pour%20intilij.png)
> Génération d'un jeton d'authentification personnel pour relier l'IDE à SonarQube.

![Connexion à SonarQube](docs/screenshots/connection%20to%20sonarQube.png)
> Configuration de la connexion au serveur SonarQube.

![Connexion à SonarQube depuis IntelliJ](docs/screenshots/connection%20to%20sonarQube%20depuis%20intilij.png)
> Liaison active entre IntelliJ IDEA (SonarLint / plugin) et SonarQube pour l'analyse locale en temps réel.

![Vue du code dans IntelliJ IDEA](docs/screenshots/intilij%20code.png)
> Aperçu de l'environnement de développement multi-module sous IntelliJ IDEA.

---

## Organisation du dépôt Maven

```text
K-Bank/
├── client-web/                  # Interface Angular pour les clients (port 4200, hors Maven)
├── account-service/             # Gestion clients, comptes, cartes et mouvements (:8081)
├── auth-service/                # Authentification, rôles et émission JWT (:8087)
├── fees-fx-service/             # Calcul de frais et conversions de devises (:8083)
├── kguard-service/              # Scoring de risque et antifraude (:8084)
├── notification-service/        # Notifications et envoi d'e-mails SMTP (:8085)
├── rag-agent-service/           # Agent RAG (pgvector + ONNX/DJL) et serveur MCP (:8086)
├── transaction-contracts/       # Commandes et événements Axon partagés
├── transaction-service/         # Agrégat Axon, projections, réclamations, audit (:8082)
├── infrastructure/
│   ├── api-gateway/             # Spring Cloud Gateway + Swagger agrégé (:8090)
│   ├── config-repo/             # Fichiers de configuration partagés (profil native)
│   ├── config-server/           # Spring Cloud Config Server (:8888)
│   └── eureka-server/           # Netflix Eureka Discovery Server (:8761)
├── compose.yaml                 # PostgreSQL 16 (pgvector) & Axon Server
└── pom.xml                      # Agrégateur Maven multi-module (Java 21)
```

*Namespace Java : `com.krachelfahd`*
