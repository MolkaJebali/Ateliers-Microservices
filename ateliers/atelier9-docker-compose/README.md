# Atelier 9 — Orchestration multi-conteneurs avec Docker Compose

Architecture Web Distribuée — ESPRIT — A.U. 2026-2027

**Équipe :** Molka Jebali, Zeineb Arfaoui

## Objectifs

- Écrire un fichier [`docker-compose.yml`](../../docker-compose.yml) orchestrant les microservices, le serveur de découverte, l'API Gateway, les bases/brokers et Keycloak.
- Construire et démarrer l'application multi-conteneurs localement en une seule commande.
- Exporter et importer le realm Keycloak (`JobBoardKeycloack`) dans le conteneur Keycloak.
- Publier les images sur **Docker Hub**, puis déployer l'architecture sur **KillerCoda**.

## Ce qui a été implémenté

| Élément | Description | Fichier |
|---|---|---|
| Orchestration Compose | Stack `ateliers-microservices` à 7 services, volumes et healthchecks | [`docker-compose.yml`](../../docker-compose.yml) |
| Dockerfile Eureka | Build multi-étapes Maven + JRE 17, port `8761` | [`backend/eureka/Dockerfile`](../../backend/eureka/Dockerfile) |
| Dockerfile Gateway | Build multi-étapes Maven + JRE 17, port `8090` | [`backend/gateway/Dockerfile`](../../backend/gateway/Dockerfile) |
| Dockerfile Candidat | Build multi-étapes Maven + JRE 17, port `8081` | [`backend/microservices/candidat/Dockerfile`](../../backend/microservices/candidat/Dockerfile) |
| Dockerfile Job | Build multi-étapes Maven + JRE 17, port `8082` | [`backend/microservices/job/Dockerfile`](../../backend/microservices/job/Dockerfile) |
| Compose pour KillerCoda | Variante sans `build:` ni montage local `job_db.sql` (images Docker Hub uniquement) | [`docker-compose.killercoda.yml`](./docker-compose.killercoda.yml) |

### Services orchestrés dans `docker-compose.yml`

| Service | Conteneur | Image | Port(s) | Dépendances / rôle |
|---|---|---|---|---|
| `eureka` | `eureka` | `${DOCKER_USERNAME:-molkajebali}/atelier-eureka:v1.0` | `8761` | Registre Eureka |
| `mysqldb` | `mysqldb` | `mysql:8.4` | `3306` | Base `job_db`, initialisée par `job_db.sql`, volume `mysqldb_data` |
| `rabbitmq` | `rabbitmq` | `rabbitmq:3.13-management` | `5672`, `15672` | Broker AMQP + console de management (`guest`/`guest`) |
| `keycloak` | `keycloak` | `quay.io/keycloak/keycloak:26.3.1` | `8089` | OAuth2 / OIDC (`admin`/`admin`), volume `keycloak_data` |
| `job` | `job` | `${DOCKER_USERNAME:-molkajebali}/atelier-job:v1.0` | `8082` | Dépend de `eureka`, `mysqldb` (`healthy`), `rabbitmq` (`healthy`) |
| `candidat` | `candidat` | `${DOCKER_USERNAME:-molkajebali}/atelier-candidat:v1.0` | `8081` | Dépend de `eureka`, `rabbitmq` (`healthy`), `keycloak` |
| `gateway` | `gateway` | `${DOCKER_USERNAME:-molkajebali}/atelier-gateway:v1.0` | `8090` | Dépend de `eureka`, `candidat`, `job`, `keycloak` |

```mermaid
flowchart LR
    Client[Client / Postman / Swagger] --> Gateway[gateway :8090]
    Gateway -->|lb://candidat| Candidat[candidat :8081]
    Gateway -->|lb://job| Job[job :8082]
    Job --> MySQL[(mysqldb :3306)]
    Job -->|jobQueue| Rabbit[rabbitmq :5672]
    Rabbit --> Candidat
    Eureka[eureka :8761] -. découverte .-> Gateway
    Eureka -. découverte .-> Candidat
    Eureka -. découverte .-> Job
    Keycloak[keycloak :8089] -. JWKS / JWT .-> Gateway
    Keycloak -. JWKS / JWT .-> Candidat
```

## Adaptations par rapport à l'énoncé

1. **Absence de `config-server`** : le projet ne comporte pas de Spring Cloud Config Server ; la configuration des conteneurs est injectée via les variables `environment` dans `docker-compose.yml`.
2. **Ajout de RabbitMQ** : `rabbitmq:3.13-management` est intégré avec un `healthcheck` afin que `job` et `candidat` (Atelier 5) démarrent une fois le broker prêt.
3. **Ports du projet conservés** : Gateway sur `8090`, Candidat sur `8081`, Job sur `8082`, Eureka sur `8761`, Keycloak sur `8089` (au lieu de `9999` / `8080` / `8099` dans l'exemple générique du sujet).
4. **MySQL 8.4 avec healthcheck et script d'init** : utilisation de `mysql:8.4` (`job_db`) et montage de `backend/microservices/job/database/job_db.sql` dans `/docker-entrypoint-initdb.d/`, avec attente `condition: service_healthy`.
5. **Séparation `ISSUER_URI` et `JWK_SET_URI` pour Keycloak** :
   - `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=http://localhost:8089/realms/JobBoardKeycloack` correspond au champ `iss` des jetons récupérés depuis la machine hôte (Postman).
   - `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI=http://keycloak:8089/realms/JobBoardKeycloack/protocol/openid-connect/certs` permet à `gateway` et `candidat` de récupérer les clés publiques via le réseau interne Docker.
6. **Communication inter-conteneurs** : utilisation des noms de services Docker (`http://eureka:8761/eureka`, `mysqldb`, `rabbitmq`, `keycloak`) au lieu de `localhost`.

## Étape 1 & 2 — Démarrer l'application multi-conteneurs en local

Depuis la racine du dépôt (`codeSource_correctionProsit`) :

```powershell
$env:DOCKER_USERNAME = "<votre-username-dockerhub>"
docker compose up --build -d
docker compose ps
docker compose logs -f
```

### URLs de vérification locale

| Service | URL |
|---|---|
| Eureka Dashboard | <http://localhost:8761> |
| API Gateway (Swagger unifié) | <http://localhost:8090/swagger-ui.html> |
| Candidat (Swagger) | <http://localhost:8081/swagger-ui.html> |
| Job (Swagger) | <http://localhost:8082/swagger-ui.html> |
| RabbitMQ Management | <http://localhost:15672> (`guest` / `guest`) |
| Keycloak Admin Console | <http://localhost:8089> (`admin` / `admin`) |

Arrêt de la stack :

```powershell
# Arrêter en conservant les volumes mysqldb_data et keycloak_data
docker compose down

# Arrêter et réinitialiser aussi les volumes persistants
docker compose down -v
```

## Étape 3 — Exporter puis importer le realm Keycloak

1. Arrêter complètement l'instance Keycloak locale (`Ctrl+C`), puis exporter le realm depuis le dossier `bin` de Keycloak :

```powershell
.\kc.bat export --realm JobBoardKeycloack --file JobBoardKeycloack-export.json
```

2. Ouvrir la console Keycloak conteneurisée sur <http://localhost:8089> (`admin` / `admin`).
3. Cliquer sur **Create realm** → **Browse** → sélectionner `JobBoardKeycloack-export.json` en conservant le nom `JobBoardKeycloack` → **Create**.

> Tant que le realm `JobBoardKeycloack` n'est pas importé dans le conteneur `keycloak`, `candidat` et `gateway` peuvent attendre ou rejeter les requêtes JWT tant que l'endpoint JWK du realm n'est pas disponible.

## Étape 4 — Docker Hub et déploiement sur KillerCoda

### 1. Construire et pousser toutes les images sur Docker Hub

```powershell
docker login
$env:DOCKER_USERNAME = "<votre-username-dockerhub>"
docker compose build
docker compose push
```

Les 4 dépôts créés sur Docker Hub sont :
- `<username>/atelier-eureka:v1.0`
- `<username>/atelier-job:v1.0`
- `<username>/atelier-candidat:v1.0`
- `<username>/atelier-gateway:v1.0`

### 2. Déployer sur KillerCoda (Ubuntu Playground)

Sur <https://killercoda.com/> (**Playgrounds → Ubuntu**), utiliser le contenu de [`docker-compose.killercoda.yml`](./docker-compose.killercoda.yml) (qui supprime les sections `build:` et le montage local `job_db.sql`, puisque `job` crée le schéma avec `spring.jpa.hibernate.ddl-auto=update`) :

```bash
export DOCKER_USERNAME="<votre-username-dockerhub>"
cat > docker-compose.yml << 'EOF'
# Coller ici le contenu de ateliers/atelier9-docker-compose/docker-compose.killercoda.yml
EOF

docker compose up -d
docker ps
docker compose logs -f
```

Pour tester Eureka ou la Gateway depuis KillerCoda : menu **Traffic / Ports** → saisir `8761` (Eureka) ou `8090` (Gateway) dans **Custom port** → **Access**.

## Captures de validation

### Captures locales réalisées

**1. Démarrage de la pile avec `docker compose up -d` et `docker compose ps`**

![Démarrage Docker Compose](docs/images/01-compose-up.png)

**2. Pile `ateliers-microservices` dans Docker Desktop**

![Pile ateliers-microservices dans Docker Desktop](docs/images/02-docker-desktop-stack.png)

**3. Dashboard Eureka (`CANDIDAT`, `GATEWAY`, `JOB` enregistrés)**

![Dashboard Eureka des conteneurs](docs/images/03-eureka-all-containers.png)

**4. Realm `JobBoardKeycloack` actif dans Keycloak (`http://localhost:8089`)**

![Realm JobBoardKeycloack actif](docs/images/04-keycloak-realm.png)

**5. Appels authentifiés via l'API Gateway (`http://localhost:8090/jobs` et `/candidat`)**

![Test Gateway authentifié avec Keycloak](docs/images/05-gateway-test.png)

**6. Images locales construites dans Docker Desktop**

![Images locales Docker Compose](docs/images/06-docker-desktop-images.png)

**7. Publication sur Docker Hub (`docker compose push` et dépôts `molkajebali/*`)**

![Publication Docker Hub Docker Compose](docs/images/07-docker-hub-images.png)

**8. Démarrage de la pile sur KillerCoda (`docker compose up -d`, 7/7 conteneurs)**

![Conteneurs Docker Compose démarrés sur KillerCoda](docs/images/08-killercoda-compose-ps.png)

## Dépannage

| Symptôme | Vérification |
|---|---|
| `candidat` ou `gateway` échoue au démarrage sur Keycloak | Importer le realm `JobBoardKeycloack` dans Keycloak (`8089`) puis redémarrer `candidat` et `gateway` (`docker compose restart candidat gateway`). |
| `job` redémarre en boucle au premier lancement | Attendre que `mysqldb` passe `healthy` ; vérifier les logs avec `docker compose logs mysqldb job`. |
| Conflit de port (`3306`, `5672`, `8089`, `8761`) | Arrêter les instances locales (XAMPP/MySQL, RabbitMQ, Keycloak ou services lancés hors Docker) avant `docker compose up`. |
| `Job_db` vide sur KillerCoda | `docker-compose.killercoda.yml` crée les tables via JPA (`ddl-auto=update`) ; insérer une catégorie et une offre via `POST /api/categories` puis `POST /api/jobs`. |
