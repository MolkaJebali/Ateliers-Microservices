# Atelier 6 — Implémentation « API Gateway »

Architecture Web Distribuée — ESPRIT — A.U. 2026-2027
**Équipe :** Molka Jebali, Zeineb Arfaoui

> **État de ce livrable** : le Gateway a été compilé et vérifié avec `mvnw clean verify`. Le portail Swagger unifié et les routes de documentation de Job et Candidat ont également été testés localement. Les captures déjà obtenues sont intégrées ci-dessous ; les preuves du load balancing et l'exécution Postman restent à ajouter.

## Ce qui a été fait

| Partie | Contenu | Fichier(s) |
|---|---|---|
| 1 | Projet Spring Boot 3.2.12 / Cloud 2023.0.4 avec `spring-cloud-starter-gateway` + `spring-cloud-starter-netflix-eureka-client`, `@EnableDiscoveryClient` (`@EnableEurekaClient` n'existe plus) | `backend/gateway/pom.xml`, `GatewayApplication.java` |
| 2 | Routes **statiques** — Méthode 1 (classe Java, profil `java-static`) et Méthode 2 (properties, profil `static`) | `GatewayRoutesConfig.java`, `application-static.properties` |
| 3 | Routes **dynamiques** `lb://candidat`, `lb://job` — Méthode 1 (profil `java-dynamic`) et Méthode 2 (profil par défaut `dynamic`) ; logs DEBUG ; load balancer Random pour Candidat seul | `application-dynamic.properties`, `LoadBalancerConfig.java`, `CandidatLoadBalancerConfig.java` |
| 4 | Portail Swagger unifié (springdoc **webflux**-ui, la Gateway étant réactive) + collection Postman | `application.properties`, `Atelier_API_Gateway.postman_collection.json` |

## Adaptations par rapport à l'énoncé (à connaître)

1. **Port de la Gateway = 8090** : le microservice Candidature occupe 8085 et Oracle utilise 8080 sur cette machine. Swagger unifié : <http://localhost:8090/swagger-ui.html>.
2. **Ports réels** : Candidat = **8081**, Job = **8082** (l'énoncé donne l'inverse à titre d'exemple).
3. **Chemins** : les microservices exposent `/api/candidates` et `/api/jobs`, pas `/candidat` ni `/jobs`. La Gateway garde les chemins publics de l'énoncé (`/candidat/**`, `/jobs/**`) et les réécrit avec le filtre `RewritePath` (`/candidat/1` → `/api/candidates/1`). Sans cette réécriture, la Gateway renverrait 404.
4. **Documentation OpenAPI** : routes dédiées `/candidat/v3/api-docs` → `/v3/api-docs` (déclarées *avant* les routes métier), sinon la réécriture ci-dessus casserait l'agrégation Swagger.
5. **Échappement** : dans un `.properties`, `${segment}` doit s'écrire `$\{segment}`.
6. **Données** : H2 de Candidat est vide au démarrage → `GET /candidat/1` renvoie 404 tant qu'aucun candidat n'est créé (la collection Postman fait d'abord un `POST`). Job est alimenté par `job_db.sql`.
7. Les deux microservices ont reçu `server.forward-headers-strategy=framework` + des routes « chemins natifs » `/api/**` sur la Gateway, pour que le bouton *Try it out* du portail passe bien par la Gateway.
8. Le bonus Circuit Breaker (non noté) n'est pas implémenté.

## Lancement

Ordre : MySQL (XAMPP) → Eureka → Candidat (+ `run-candidat-2.bat`, port 8091) → Job → Gateway.

```bat
start-all.bat                :: lance aussi la Gateway
run-gateway.bat              :: profil dynamic (défaut)
run-gateway.bat static       :: Partie 2, Méthode 2 (Eureka non utilisé)
run-gateway.bat java-static  :: Partie 2, Méthode 1
run-gateway.bat java-dynamic :: Partie 3, Méthode 1
run-gateway-random.bat       :: profils dynamic + random : Random sur Candidat (Q3)
```

Test rapide : `curl http://localhost:8090/jobs` · `curl http://localhost:8090/candidat`

## Partie 3 — Question 2.b : algorithme par défaut

**Réponse attendue : Round Robin.** Spring Cloud LoadBalancer utilise `RoundRobinLoadBalancer` quand rien n'est configuré.

Comment le constater : lancez **deux instances de Candidat** (8081 et 8091), puis envoyez 4-6 fois `GET http://localhost:8090/candidat`. Dans la console de la Gateway, la ligne `ReactiveLoadBalancerClientFilter ... url chosen: http://<ip>:8081/api/candidates` (niveau TRACE, activé dans `application.properties`) alterne **8081, 8091, 8081, 8091…** ; les logs `reactor.netty.http.client` montrent le même alternement dans l'adresse distante.

Validation locale : six appels `GET /candidat` via la Gateway ont tous répondu HTTP 200, avec les instances sélectionnées dans l'ordre **8081 → 8091 → 8081 → 8091 → 8081 → 8091**.

Captures des requêtes traitées par chaque instance :

![Requête Gateway traitée par Candidat sur le port 8081](docs/images/q2b-round-robin-8081.png)

![Requête Gateway traitée par Candidat sur le port 8091](docs/images/q2b-round-robin-8091.png)

## Partie 3 — Question 3 : autres algorithmes et Random pour Candidat seul

Algorithmes existants : **Round Robin** (défaut), **Random**, et — historiquement via Netflix Ribbon — Weighted Response Time, Zone Avoidance, Best Available, Availability Filtering. Spring Cloud LoadBalancer fournit nativement `RoundRobinLoadBalancer` et `RandomLoadBalancer` ; les autres sont à écrire soi-même (`ReactorServiceInstanceLoadBalancer`) ou à obtenir via une extension (zone-preference, same-instance-preference, weighted…).

Configuration réalisée :

- `LoadBalancerConfig` (profil `random`, donc inactif par défaut → Q2.b en Round Robin) : `@Configuration` + `@LoadBalancerClient(name = "candidat", configuration = CandidatLoadBalancerConfig.class)`.
- `CandidatLoadBalancerConfig` : bean `RandomLoadBalancer`. **Cette classe ne porte volontairement pas `@Configuration`** (le squelette de l'énoncé en met une) : sinon elle serait scannée globalement et Random s'appliquerait aussi à Job, ce qui contredit « uniquement au service Candidat ».

Test : mêmes requêtes sur `/candidat` → l'ordre des ports n'est plus régulier (ex. 8081, 8081, 8091, 8081…). Sur `/jobs` (deux instances de Job à lancer si vous voulez le vérifier), l'alternement Round Robin reste.

Validation locale avec le profil `random` : les logs Gateway montrent des requêtes Candidat envoyées aux deux instances (8081 et 8091). Les captures sont recadrées sur les lignes `url chosen` afin de ne pas exposer les cookies de session.

![Random sélectionne l'instance Candidat sur le port 8081](docs/images/q3-random-8081.png)

![Random sélectionne l'instance Candidat sur le port 8091](docs/images/q3-random-8091.png)

## Partie 4

- Portail : <http://localhost:8090/swagger-ui.html>, liste déroulante « Candidat » / « Job ».
- Collection : `Atelier_API_Gateway.postman_collection.json` (variable `gateway` = `http://localhost:8090`). Contient 3 requêtes Candidat (POST, liste, GET par id), 2 Job, 2 api-docs, chacune avec des tests de statut.

Captures du portail Swagger unifié, avec chaque définition sélectionnée :

![Documentation Job via le Gateway](docs/images/swagger-job.png)

![Documentation Candidat via le Gateway](docs/images/swagger-candidat.png)

## Checklist du rendu (à faire sur votre machine)

- [x] Captures des logs Gateway montrant les deux instances Candidat (8081 et 8091) → **Q2.b** (`docs/images/q2b-round-robin-8081.png`, `docs/images/q2b-round-robin-8091.png`)
- [x] Captures des logs avec Random actif montrant les instances Candidat 8081 et 8091 → **Q3** (`docs/images/q3-random-8081.png`, `docs/images/q3-random-8091.png`)
- [x] Captures du portail Swagger unifié affichant les définitions Candidat et Job → **Partie 4** (`docs/images/swagger-candidat.png`, `docs/images/swagger-job.png`)
- [ ] Collection Postman exportée : le fichier fourni est prêt, ré-exportez-le depuis Postman après exécution si vous voulez y inclure vos résultats
