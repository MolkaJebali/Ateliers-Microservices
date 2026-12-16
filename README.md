# Ateliers Microservices

Projet pédagogique d'architecture distribuée pour le module **Architecture Web Distribuée**. Il rassemble cinq microservices, un serveur Eureka et une API Gateway, ainsi que des ateliers sur la découverte de services, l'observabilité, OpenFeign et RabbitMQ.

## Architecture

```mermaid
flowchart LR
    Client[Client HTTP / Swagger] --> Gateway[API Gateway :8090]
    Gateway -->|lb://candidat| Candidate[Candidat :8081 / :8091]
    Gateway -->|lb://job| Job[Job :8082]
    Candidate -->|OpenFeign| Job
    Job -->|Publie dans jobQueue| Rabbit[RabbitMQ :5672]
    Rabbit -->|Consomme| Candidate
    Job --> MySQL[(MySQL :3306)]
    Candidate --> H2[(H2 en mémoire)]
    Eureka[Eureka :8761] -. découverte .-> Gateway
    Eureka -. découverte .-> Candidate
    Eureka -. découverte .-> Job
    Eureka -. découverte .-> Candidature[Candidature :8085]
    Eureka -. découverte .-> Meeting[Meeting :8083]
    Eureka -. découverte .-> Notification[Notification :8084]
```

### Services et interfaces

| Composant | Technologie | Port(s) | Rôle / accès |
|---|---|---:|---|
| Eureka Server | Spring Boot / Spring Cloud | 8761 | Registre des services : [dashboard](http://localhost:8761) |
| API Gateway | Spring Cloud Gateway | 8090 | Routage, équilibrage de charge et Swagger unifié : [Swagger UI](http://localhost:8090/swagger-ui.html) |
| Keycloak (ateliers 6 et 7) | Serveur OAuth 2.0 / OpenID Connect | 8089 | Émet les JWT vérifiés par la Gateway et Candidat |
| Candidat | Spring Boot, H2 | 8081, seconde instance optionnelle sur 8091 | API protégée par JWT et rôles Keycloak, OpenFeign, consommateur RabbitMQ : [API](http://localhost:8081/swagger-ui.html) |
| Job | Spring Boot, MySQL | 8082 | Gestion des offres et catégories, client RabbitMQ : [API](http://localhost:8082/swagger-ui.html) |
| Candidature | Spring Boot | 8085 | Service enregistré dans Eureka : [endpoint de test](http://localhost:8085/mic3/candidature/hello) |
| Meeting | Node.js / Express | 8083 | Squelette avec endpoint de test et Swagger : [Swagger UI](http://localhost:8083/swagger-ui) |
| Notification | Python / FastAPI | 8084 | Squelette avec endpoint de test et documentation : [Swagger UI](http://localhost:8084/swagger-ui) |
| RabbitMQ | Broker AMQP | 5672 | Notifications asynchrones Job → Candidat ; interface de gestion facultative sur 15672 |
| MySQL | Base de données | 3306 | Stockage des catégories et offres du service Job |

Les services enregistrés dans Eureka portent les noms `CANDIDAT`, `JOB`, `CANDITATURE`, `MEETING` et `NOTIFICATION`. Le nom `CANDITATURE` correspond à la valeur actuelle de `spring.application.name`.

## Fonctionnalités principales

- **Découverte de services** avec Eureka.
- **Observabilité** via Actuator : santé, informations, métriques et niveaux de logs pour les services concernés.
- **Communication synchrone** avec OpenFeign : Candidat récupère les offres de Job et peut les associer aux favoris d'un candidat.
- **Communication asynchrone** avec RabbitMQ : la création d'une offre publie une notification dans `jobQueue`, consommée par Candidat.
- **API Gateway** : routes dynamiques résolues par Eureka, équilibrage Round Robin par défaut, stratégie Random pour Candidat en mode démonstration, portail Swagger agrégé pour Candidat et Job, et validation des JWT Keycloak. Candidat vérifie également les JWT et applique les rôles `user` et `admin`.
- **Meeting** et **Notification** sont actuellement des bases de service avec endpoints de démonstration ; leur logique métier est à compléter.

## Prérequis

- Windows PowerShell et Java. Les scripts `.bat` configurent actuellement `JAVA_HOME` sur `C:\Program Files\Java\jdk-19` ; adaptez cette valeur dans les scripts si Java est installé ailleurs.
- MySQL local sur le port `3306` (la configuration fournie utilise `root` sans mot de passe).
- RabbitMQ local sur `localhost:5672` (configuration par défaut : `guest` / `guest`).
- Pour l’atelier Keycloak, une instance Keycloak accessible sur `localhost:8089` et un client `gateway` configuré en *Client Credentials* ; suivre le [guide de l’atelier 6](ateliers/atelier6-keycloak-gateway/README.md).
- Pour l’atelier 7, le realm doit aussi contenir le client `candidat-service`, les rôles `user`/`admin` et les utilisateurs de test ; suivre le [guide de l’atelier 7](ateliers/atelier7-keycloak-microservice/README.md).
- Node.js 18+ et npm pour Meeting.
- Python 3.11+ et pip pour Notification.

Les projets Java possèdent leur propre Maven Wrapper (`mvnw.cmd`). Il n'est pas nécessaire d'installer Maven séparément.

## Installation et démarrage

### 1. Préparer les dépendances

Démarrer MySQL avec votre installation locale (par exemple XAMPP), puis initialiser la base Job si nécessaire :

```powershell
.\setup-database.bat
```

> **Attention :** `backend/microservices/job/database/job_db.sql` supprime puis recrée les tables `job` et `category` et insère des données d'exemple. Ne relancez pas ce script si vous souhaitez conserver les données existantes.

Démarrer également RabbitMQ avant les services Candidat et Job. Le projet se connecte au broker local ; Docker n'est pas requis si RabbitMQ est déjà installé comme service.

Installer les dépendances Node et Python une fois :

```powershell
Push-Location .\backend\microservices\meeting
npm ci
Pop-Location

Push-Location .\backend\microservices\notification
python -m venv venv
.\venv\Scripts\python.exe -m pip install -r requirements-dev.txt
Pop-Location
```

### 2. Lancer l'ensemble du système

Depuis la racine du dépôt :

```powershell
.\start-all.bat
```

Le script ouvre des consoles séparées, démarre Eureka, attend son initialisation, puis lance les services et le Gateway. MySQL, RabbitMQ et les dépendances Node/Python doivent être prêts avant de l'exécuter.

### 3. Lancer uniquement les composants nécessaires

Depuis la racine, les scripts suivants démarrent les composants dans des fenêtres séparées :

```powershell
.\run-eureka.bat
.\run-candidat.bat
.\run-job.bat
.\run-gateway.bat
```

Démarrer Eureka avant les services qui s'y enregistrent, puis démarrer les microservices avant le Gateway. Pour une démonstration RabbitMQ, démarrer le broker avant Candidat et Job.

Les autres scripts disponibles sont `run-candidature.bat`, `run-meeting.bat` et `run-notification.bat`. Pour démarrer une deuxième instance de Candidat sur le port 8091, utiliser `run-candidat-2.bat`.

## Atelier 8 - Dockerisation du microservice Candidat

Voir le [guide complet de l'atelier 8](ateliers/atelier8-docker/README.md). Depuis la racine du dépôt, construire l'image locale :

```powershell
docker build -t demo .
```

Le Dockerfile utilise Maven et Java 17 dans une première étape de build, puis lance uniquement le JAR Spring Boot avec une image JRE légère.

Démarrer le conteneur :

```powershell
docker run -d --name demoContainer -p 8083:8081 demo
```

Tester le microservice :

```powershell
curl http://localhost:8083/api/candidates
```

Pour publier l'image sur Docker Hub :

```powershell
docker login
docker tag demo <username>/demo:v1.0
docker push <username>/demo:v1.0
```

Sur KillerCoda ou toute autre machine Docker :

```bash
docker pull <username>/demo:v1.0
docker run -d --name candidat1 -p 8082:8081 <username>/demo:v1.0
curl http://localhost:8082/api/candidates
```

## Atelier 9 - Docker Compose

Voir le [guide complet de l'atelier 9](ateliers/atelier9-docker-compose/README.md). Le fichier [docker-compose.yml](docker-compose.yml) orchestre Eureka, Candidat, Job, Gateway, MySQL, RabbitMQ et Keycloak.

Depuis la racine du dépôt, démarrer toute l’application :

```powershell
$env:DOCKER_USERNAME="<username>"
docker compose up --build -d
docker compose ps
docker compose logs -f
```

Accès locaux :

```text
Eureka :    http://localhost:8761
Gateway :   http://localhost:8090/swagger-ui.html
Candidat :  http://localhost:8081/swagger-ui.html
Job :       http://localhost:8082/swagger-ui.html
RabbitMQ :  http://localhost:15672
Keycloak :  http://localhost:8089
MySQL :     localhost:3306
```

Arrêter les conteneurs :

```powershell
docker compose down
```

Conserver les volumes MySQL et Keycloak au redémarrage :

```powershell
docker compose down
docker compose up --build -d
```

Supprimer aussi les données persistantes :

```powershell
docker compose down -v
```

Publier toutes les images sur Docker Hub :

```powershell
docker login
$env:DOCKER_USERNAME="<username>"
docker compose build
docker compose push
```

Sur KillerCoda, récupérer le fichier Compose sans les sections `build`, puis remplacer les noms d’images par celles publiées sur Docker Hub. Démarrer ensuite :

```bash
docker compose up -d
docker compose ps
docker compose logs
```

## Utilisation rapide

### API Gateway

- Swagger unifié : <http://localhost:8090/swagger-ui.html>
- Candidat via Gateway : `GET http://localhost:8090/candidat` (réécrit vers `/api/candidates`)
- Offres via Gateway : `GET http://localhost:8090/jobs` (réécrit vers `/api/jobs`)
- Routes chargées : <http://localhost:8090/actuator/gateway/routes>
- Documentation OpenAPI via Gateway : `/candidat/v3/api-docs` et `/jobs/v3/api-docs`

Les routes métier et Swagger exigent un JWT Keycloak ; voir le [guide de l’atelier 6](ateliers/atelier6-keycloak-gateway/README.md) pour configurer le realm et tester les accès. La stratégie par défaut est Round Robin. Pour la démonstration Random sur Candidat, arrêter le Gateway normal et lancer `run-gateway-random.bat`. Les deux instances Candidat doivent être enregistrées dans Eureka.

Le port Gateway est `8090` : le port `8080` est utilisé par d'autres logiciels sur l'environnement de développement d'origine.

### OpenFeign

Avec Job et Candidat démarrés, les exemples suivants appellent Job depuis Candidat :

```text
GET  http://localhost:8081/api/candidates/jobs
GET  http://localhost:8081/api/candidates/jobs/1
POST http://localhost:8081/api/candidates/1/favorite-jobs/1
GET  http://localhost:8081/api/candidates/1/favorite-jobs
```

Le candidat doit exister et l'offre référencée doit être présente dans Job. Les données Candidat sont stockées dans H2 en mémoire : elles sont propres à chaque instance et sont réinitialisées au redémarrage.

### RabbitMQ

Créer une offre via Job publie un message `Nouvelle offre disponible : <nom>` dans la file `jobQueue`. La console Job affiche la publication ; une instance Candidat affiche la notification consommée.

## Santé des services

Les services Spring Boot exposent notamment :

```text
http://localhost:8081/actuator/health
http://localhost:8082/actuator/health
http://localhost:8085/actuator/health
```

Meeting et Notification exposent `/health` et `/info` sur leurs ports respectifs. Le statut détaillé des services enregistrés est visible dans le dashboard Eureka.

## Tests

Exécuter les tests Java depuis le dossier de chaque module :

```powershell
Push-Location .\backend\microservices\candidat
.\mvnw.cmd test
Pop-Location

Push-Location .\backend\microservices\job
.\mvnw.cmd test
Pop-Location

Push-Location .\backend\gateway
.\mvnw.cmd clean verify
Pop-Location
```

Les autres modules Java disposent également de leur wrapper dans `backend\eureka` et `backend\microservices\canditature`. Pour Meeting et Notification :

```powershell
Push-Location .\backend\microservices\meeting
npm test
Pop-Location

Push-Location .\backend\microservices\notification
.\venv\Scripts\python.exe -m pytest
Pop-Location
```

## Documentation des ateliers

- [Atelier 1 — Eureka Server](ateliers/atelier1-eureka/README.md)
- [Atelier 2 — Actuator](ateliers/atelier2-actuator/README.md)
- [Atelier 3 — API Gateway](ateliers/atelier3-gateway/README.md)
- [Atelier 4 — OpenFeign](ateliers/atelier4-openfeign/README.md)
- [Atelier 5 — RabbitMQ](ateliers/atelier5-rabbitmq/README.md)
- [Atelier 6 — Sécurisation de la Gateway avec Keycloak](ateliers/atelier6-keycloak-gateway/README.md)
- [Atelier 7 — Sécurisation du microservice Candidat avec Keycloak](ateliers/atelier7-keycloak-microservice/README.md)
- [Atelier 8 — Dockerisation du microservice Candidat](ateliers/atelier8-docker/README.md)
- [Atelier 9 — Orchestration avec Docker Compose](ateliers/atelier9-docker-compose/README.md)

Les captures de validation sont rangées dans les dossiers `docs/images` de chaque atelier. Les diagrammes du projet se trouvent dans `documentation/diagrams`.

## Structure du dépôt

```text
.
├── ateliers/                         Guides et preuves des ateliers
├── backend/
│   ├── eureka/                       Serveur Eureka
│   ├── gateway/                      API Gateway
│   └── microservices/
│       ├── candidat/                 Spring Boot, H2, OpenFeign, RabbitMQ
│       ├── job/                      Spring Boot, MySQL, RabbitMQ
│       ├── canditature/              Spring Boot
│       ├── meeting/                  Node.js / Express
│       └── notification/             Python / FastAPI
├── documentation/                    Diagrammes
├── Dockerfile                        Dockerisation du microservice Candidat (Atelier 8)
├── docker-compose.yml                Orchestration multi-conteneurs (Atelier 9)
├── setup-database.bat
├── start-all.bat
└── test-all.bat
```
