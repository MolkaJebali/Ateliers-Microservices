# Atelier 6 — Sécuriser l’API Gateway avec Keycloak

## Objectif

La Gateway agit comme **OAuth2 Resource Server** : elle vérifie la signature, l’émetteur et l’expiration des JWT Keycloak avant de laisser passer une requête vers Candidat, Job ou la documentation Swagger. Elle transmet ensuite l’en-tête `Authorization: Bearer ...` au service ciblé.

> **Flux utilisé :** le client (Postman ou `curl`) obtient un access token auprès de Keycloak avec le flux *Client Credentials*, puis le présente à la Gateway. La Gateway ne redirige pas le client vers une page de connexion : elle attend un bearer token.

```mermaid
sequenceDiagram
    participant C as Client / Postman
    participant K as Keycloak :8089
    participant G as Gateway :8090
    participant E as Eureka :8761
    participant M as Microservice
    C->>K: Client Credentials (gateway)
    K-->>C: Access token JWT
    C->>G: Requête + Authorization: Bearer JWT
    G->>K: Récupération des clés publiques (JWKS)
    G->>G: Vérifie signature, issuer et expiration
    G->>E: Résolution du service (lb://)
    G->>M: Requête authentifiée + bearer token
    M-->>C: Réponse via la Gateway
```

## Adaptations au projet

- Le Gateway de ce dépôt écoute sur **8090** (le sujet donne 8093 à titre d’exemple).
- Le realm du sujet est conservé sous son nom exact, `JobBoardKeycloack`.
- La configuration utilise `spring-boot-starter-oauth2-resource-server`, l’artifact compatible avec la version Spring Boot **3.2.12** de ce projet. Le nom de starter suggéré pour Spring Boot 4 n’est pas utilisé ici.
- Le Gateway utilise déjà WebFlux via Spring Cloud Gateway ; aucune seconde dépendance WebFlux n’est nécessaire.
- `/actuator/health`, `/actuator/info` et `/eureka/**` sont publics. Toute autre route, y compris les routes métier et Swagger, exige un JWT valide.

## 1. Démarrer Keycloak

Utiliser une instance Keycloak 26 ou plus récente accessible sur `http://localhost:8089`. En mode développement, définir les identifiants d’administration dans le terminal, puis démarrer Keycloak :

```powershell
$env:KC_BOOTSTRAP_ADMIN_USERNAME = "admin"
$env:KC_BOOTSTRAP_ADMIN_PASSWORD = Read-Host "Mot de passe temporaire de l'administrateur Keycloak"
.\bin\kc.bat start-dev --http-port=8089
```

Ne pas enregistrer de mot de passe réel dans le dépôt. Après le démarrage, ouvrir <http://localhost:8089/admin/>.

## 2. Créer le realm et le client

Dans la console d’administration :

1. Créer le realm **`JobBoardKeycloack`**.
2. Dans ce realm, créer un client avec **Client ID** `gateway`.
3. Activer **Client authentication** (client confidentiel) et **Service accounts roles**.
4. Désactiver **Standard flow** et **Direct access grants** pour ce test *Client Credentials*.
5. Enregistrer, ouvrir l’onglet **Credentials** et relever le secret du client. Ne pas le publier ni l’ajouter aux fichiers du projet.

Le sujet mentionne les URLs `http://localhost:8093` ; pour le port réel de ce projet, utiliser `http://localhost:8090` si Keycloak demande une Root URL. Le flux *Client Credentials* n’utilise pas d’URL de redirection.

L’émetteur attendu et l’URL du token sont :

```text
Issuer       http://localhost:8089/realms/JobBoardKeycloack
Token        http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token
```

## 3. Démarrer les services

Dans des terminaux séparés, démarrer Eureka, Candidat et la Gateway. Candidat doit être enregistré dans Eureka avant le test d’une route métier.

```powershell
.\run-eureka.bat
.\run-candidat.bat
.\run-gateway.bat
```

Si RabbitMQ n’est pas disponible et que Candidat apparaît `DOWN` dans Eureka, arrêter la Gateway dynamique et lancer `.\run-gateway.bat static`. Ce profil route directement vers Candidat sur `localhost:8081` et permet de vérifier Keycloak sans dépendre de l’état RabbitMQ/Eureka.

Le JWT issuer est configurable par la variable d’environnement `KEYCLOAK_ISSUER_URI`. Par défaut, la Gateway utilise l’issuer indiqué ci-dessus. Il faut redémarrer la Gateway après tout changement de configuration.

## 4. Vérifier les accès

### Sans token — refus attendu

```powershell
curl.exe -i http://localhost:8090/candidat
```

Résultat attendu : **`HTTP/1.1 401 Unauthorized`**. Aucun appel n’est transmis au service Candidat.

### Avec un token — accès autorisé

Dans Postman, configurer **Authorization → OAuth 2.0 → Get New Access Token** :

| Champ | Valeur |
|---|---|
| Grant Type | Client Credentials |
| Access Token URL | `http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token` |
| Client ID | `gateway` |
| Client Secret | Secret relevé dans l’onglet Credentials |
| Scope | Laisser vide |
| Client Authentication | Send as Basic Auth header |

Cliquer sur **Get New Access Token**, puis **Use Token**. Envoyer ensuite `GET http://localhost:8090/candidat` avec le token sélectionné.

Résultat attendu : une réponse du service Candidat (par exemple **200 OK** si le service est disponible), et non un `401`. Le code de réponse métier dépend du service et de ses données ; un service arrêté peut produire une erreur de routage malgré l’authentification réussie.

### Token invalide — refus attendu

```powershell
curl.exe -i -H "Authorization: Bearer invalide" http://localhost:8090/candidat
```

Résultat attendu : **`HTTP/1.1 401 Unauthorized`**. Un token expiré ou émis par un autre realm doit également être refusé.

## Captures de validation

Les captures fournies pour le realm et la liste des clients sont rangées ici :

- **Realm créé** — [01-realm-created.png](./docs/images/01-realm-created.png)
- **Client `gateway` dans le realm** — [02-client-list.png](./docs/images/02-client-list.png)
- **Paramètres et URL du client** — [03-client-settings.png](./docs/images/03-client-settings.png)
- **Capacités du client** — [04-client-capabilities.png](./docs/images/04-client-capabilities.png)

Captures de test :

5. **Sans authentification** — [05-unauthenticated-401.png](./docs/images/05-unauthenticated-401.png), réponse `401 Unauthorized`.
6. **Obtention du token dans Postman** — [06-postman-token.png](./docs/images/06-postman-token.png), confirmation sans afficher le token.
7. **Candidat authentifié** — [07-authenticated-candidat.png](./docs/images/07-authenticated-candidat.png), réponse `200 OK` après **Use Token**.

Les captures doivent provenir de l’exécution locale du projet ; aucune réponse ou capture simulée n’est présentée comme une preuve d’exécution.

## Limite de sécurité

Cette configuration sécurise les requêtes **qui passent par la Gateway**. Elle ne modifie pas les règles de sécurité internes des microservices : leurs ports locaux (par exemple Candidat sur 8081) restent directement accessibles dans cette configuration de développement. Pour empêcher tout contournement en production, restreindre l’accès réseau aux microservices et/ou leur faire valider eux-mêmes les JWT.

## Dépannage

| Symptôme | Vérification |
|---|---|
| `401` avec le token obtenu | L’issuer du token doit correspondre exactement à `KEYCLOAK_ISSUER_URI` (realm, port et protocole inclus). |
| `401` après redémarrage de Keycloak | Vérifier que Keycloak est joignable sur le port 8089 et que l’horloge système est correcte. |
| `503` ou erreur de routage après authentification | Vérifier que Candidat est démarré et enregistré dans <http://localhost:8761>. |
| Impossible d’obtenir le token | Vérifier que Client authentication et Service accounts roles sont activés et que le secret du client est à jour. |
