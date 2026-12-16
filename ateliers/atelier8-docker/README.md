# Atelier 8 — Dockerisation du microservice Candidat

Architecture Web Distribuée — ESPRIT — A.U. 2026-2027

**Équipe :** Molka Jebali, Zeineb Arfaoui

## Objectifs

- Conteneuriser le microservice Spring Boot **Candidat** à l'aide d'un `Dockerfile`.
- Construire et exécuter l'image Docker localement (CLI et Docker Desktop).
- Publier l'image sur **Docker Hub**, puis la récupérer et la tester sur l'environnement cloud **KillerCoda**.

## Ce qui a été implémenté

| Élément | Rôle | Fichier |
|---|---|---|
| Exclusions du contexte Docker | Exclut `.git`, `.idea`, `.vscode`, `target`, `node_modules`, `__pycache__` et `*.log` du build | [`.dockerignore`](../../.dockerignore) |
| Dockerfile racine (build multi-étapes) | Compile le microservice Candidat avec Maven (`maven:3.9.9-eclipse-temurin-17`) puis exécute `candidat-0.0.1-SNAPSHOT.jar` sur `eclipse-temurin:17-jre` (port `8081`) | [`Dockerfile`](../../Dockerfile) |
| Copie dans `backend/` | Dockerfile identique placé sous `backend/` pour construire depuis la racine du dépôt | [`backend/Dockerfile`](../../backend/Dockerfile) |
| Documentation rapide | Commandes Docker locales, Docker Hub et KillerCoda | [`README.md`](../../README.md#atelier-8---dockerisation-du-microservice-candidat) |

### Structure du `Dockerfile`

```dockerfile
FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY backend/microservices/candidat/pom.xml pom.xml
COPY backend/microservices/candidat/.mvn .mvn
COPY backend/microservices/candidat/mvnw mvnw
COPY backend/microservices/candidat/src src

RUN chmod +x mvnw && ./mvnw -B -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/candidat-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
```

## Adaptations par rapport à l'énoncé

1. **Build multi-étapes (`AS build`)** : au lieu de lancer manuellement `mvn clean install` puis `ADD target/*.jar`, le `Dockerfile` compile directement le module avec `./mvnw -B -DskipTests package` dans une image Maven JDK 17 puis ne copie que le JAR final dans `eclipse-temurin:17-jre`.
2. **Port interne `8081`** : le microservice Candidat écoute sur le port `8081` (l'énoncé utilise `8080` à titre d'exemple). Le mappage local utilise donc `-p 8083:8081` et sur KillerCoda `-p 8082:8081`.
3. **Endpoints et sécurité Keycloak (Atelier 7)** :
   - La route métier est `/api/candidates` (au lieu de `/candidats` dans l'énoncé).
   - Candidat intègre `SecurityConfig` (Atelier 7) : `/actuator/health` et `/actuator/info` sont publics (`200 OK`), tandis que `/api/candidates` exige un JWT Keycloak valide (sans jeton, `401 Unauthorized` confirme que le conteneur Spring Boot répond et applique la sécurité).
4. **Dépendances externes en mode autonome** : si Eureka (`8761`) et RabbitMQ (`5672`) ne sont pas démarrés lors du test isolé du conteneur `demoContainer`, des avertissements de connexion peuvent apparaître dans les logs sans empêcher le serveur web Tomcat de démarrer sur le port `8081`.

## Partie I — Build et exécution locale

Depuis la racine du dépôt (`codeSource_correctionProsit`) :

```powershell
# 1. Construire l'image locale
docker build -t demo .

# 2. Vérifier l'image générée
docker images demo

# 3. Démarrer le conteneur en exposant le port 8083 -> 8081
docker run -d --name demoContainer -p 8083:8081 demo

# 4. Vérifier les conteneurs actifs et les logs
docker ps
docker logs demoContainer
```

### Tests locaux

```powershell
# Endpoint public Actuator (attendu : 200 OK, status UP)
curl.exe -i http://localhost:8083/actuator/health

# Endpoint métier protégé (attendu sans jeton : 401 Unauthorized)
curl.exe -i http://localhost:8083/api/candidates
```

> Pour obtenir `200 OK` sur `/api/candidates`, démarrer Keycloak sur le port `8089` (ou utiliser la stack complète de l'[Atelier 9](../atelier9-docker-compose/README.md)) et fournir l'en-tête `Authorization: Bearer <token>`.

## Partie II — Docker Hub et test sur KillerCoda

### 1. Publier l'image sur Docker Hub

```powershell
docker login
docker tag demo <username>/demo:v1.0
docker push <username>/demo:v1.0
```

### 2. Exécuter sur KillerCoda (Ubuntu Playground)

Ouvrir <https://killercoda.com/> → **Playgrounds** → **Ubuntu**, puis exécuter :

```bash
docker pull <username>/demo:v1.0
docker image ls
docker run -d --name candidat1 -p 8082:8081 <username>/demo:v1.0
docker ps
curl -i http://localhost:8082/actuator/health
curl -i http://localhost:8082/api/candidates
```

Pour accéder depuis le navigateur via KillerCoda : menu **Traffic / Ports** → saisir le port `8082` dans **Custom port** → **Access**, puis ajouter `/actuator/health` ou `/api/candidates` à l'URL générée.

## Captures de validation

### Captures locales réalisées

**1. Build de l'image `demo`**

![Build de l'image demo](docs/images/01-docker-build.png)

**2. Image `demo` dans Docker Desktop (Images → Local)**

![Image demo dans Docker Desktop](docs/images/02-docker-desktop-image.png)

**3. Conteneur `demoContainer` actif (`8083:8081`)**

![Conteneur demoContainer dans Docker Desktop](docs/images/03-docker-desktop-container.png)

**4. Vérification locale (`docker ps`, `/actuator/info` et `/api/candidates`)**

![Test local du conteneur demoContainer](docs/images/04-local-test.png)

### Captures Docker Hub & KillerCoda réalisées

**5. Tag et publication sur Docker Hub (`molkajebali/demo:v1.0`)**

![Push de molkajebali/demo:v1.0 sur Docker Hub](docs/images/05-docker-hub-push.png)

**6. Pull et démarrage sur KillerCoda (`docker pull`, `docker run -p 8082:8081`, `docker ps`)**

![Pull et démarrage dans KillerCoda](docs/images/06-killercoda-pull-run.png)

**7. Tests `curl` sur KillerCoda (`/actuator/info` → `200`, `/api/candidates` → `401`)**

![Tests curl dans KillerCoda](docs/images/06-killercoda-run.png)

**8. Exposition du port `8082` via Traffic / Ports dans KillerCoda**

![Exposition Traffic / Ports 8082 dans KillerCoda](docs/images/07-killercoda-traffic-ports.png)

## Dépannage

| Symptôme | Vérification |
|---|---|
| `failed to connect to the docker API` | Démarrer **Docker Desktop** et attendre que le moteur Linux soit prêt. |
| `denied: requested access to the resource is denied` lors du `push` | Vérifier `docker login` et que le tag correspond bien à `<votre-username-dockerhub>/demo:v1.0`. |
| `401 Unauthorized` sur `/api/candidates` | Comportement normal sans jeton JWT (sécurité Atelier 7) ; tester `/actuator/health` pour vérifier que le conteneur est `UP`, ou joindre un Bearer token Keycloak. |
