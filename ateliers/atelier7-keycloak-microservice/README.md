# Atelier 7 — Sécuriser le microservice Candidat avec Keycloak

## Objectif

Le microservice Candidat valide lui-même les JWT Keycloak. Ce contrôle complète celui de la Gateway : un appel direct à Candidat ne contourne donc pas l’authentification.

Les autorisations appliquées sont :

| Rôle Keycloak du client `candidat-service` | Lecture (GET) | Création, modification et suppression |
|---|---:|---:|
| `user` | Oui | Non |
| `admin` | Oui | Oui |
| Aucun rôle / aucun jeton | Non | Non |

Une requête sans jeton reçoit `401 Unauthorized`. Un jeton valide sans le rôle nécessaire reçoit `403 Forbidden`.

## 1. Configurer Keycloak

Utilisez le realm créé pour l’atelier 6 (`JobBoardKeycloack`) et vérifiez que Keycloak est accessible sur `http://localhost:8089`. Le nom de realm `Job_Board_Realm` du document de cours est un exemple : les propriétés du service doivent correspondre au realm réellement créé.

### Créer le client

Dans **Clients**, créez `candidat-service` avec le type **OpenID Connect** :

- **Client authentication** : désactivée (client public ; aucun secret client n’est utilisé).
- **Standard flow** : activé.
- **Direct access grants** : activé pour le test Postman par nom d’utilisateur et mot de passe demandé par le sujet.
- Le flux **Service accounts** n’est pas nécessaire pour les tests avec Ahmed et Amine.

### Créer les rôles et utilisateurs

Dans le client `candidat-service`, onglet **Roles**, créez les rôles client `user` et `admin`.

Dans **Users**, créez les deux utilisateurs demandés par l’atelier (Ahmed et Amine). Pour chacun :

1. Dans **Credentials**, attribuez un mot de passe de test et désactivez **Temporary**.
2. Dans **Role mapping** → **Assign role**, choisissez le filtre des rôles client et le client `candidat-service`.
3. Affectez `admin` à Ahmed et `user` à Amine.

Ce sont des rôles **client**. Des rôles portant les mêmes noms créés au niveau du realm ne seront pas lus par cette configuration.

## 2. Démarrer les services

Lancer Keycloak sur le port `8089`, puis Candidat sur le port `8081`. Depuis PowerShell :

```powershell
cd "C:\Users\Lenovo\Desktop\Esprit 4ème\App Web\codeSource_correctionProsit\codeSource_correctionProsit\backend\microservices\candidat"
.\mvnw.cmd spring-boot:run
```

Le realm utilisé par défaut est `JobBoardKeycloack`. Pour utiliser un autre realm, définir `KEYCLOAK_ISSUER_URI`, par exemple :

```powershell
$env:KEYCLOAK_ISSUER_URI = "http://localhost:8089/realms/<nom-du-realm>"
.\mvnw.cmd spring-boot:run
```

## 3. Obtenir un jeton utilisateur dans Postman

Créez une requête **POST** vers :

```text
http://localhost:8089/realms/JobBoardKeycloack/protocol/openid-connect/token
```

Dans **Body** → **x-www-form-urlencoded**, ajoutez :

| Key | Value |
|---|---|
| `grant_type` | `password` |
| `client_id` | `candidat-service` |
| `username` | nom d’utilisateur Keycloak d’Ahmed ou d’Amine |
| `password` | mot de passe de cet utilisateur Keycloak |

N’ajoutez pas de `client_secret` : le client est configuré comme public. Le mot de passe est celui attribué à Ahmed ou Amine dans **Users** → **Credentials**, pas celui du compte administrateur Keycloak.

Le flux *Password Credentials* sert ici au TP local. Il est déconseillé pour les applications de production ; ne pas le confondre avec *Client Credentials*, qui authentifie un service et non Ahmed ou Amine.

## 4. Vérifier les autorisations

Testez directement le microservice (`localhost:8081`) afin de vérifier sa propre sécurité, et non uniquement celle de la Gateway.

Pour tester ensuite à travers la Gateway, utilisez également un jeton Ahmed/Amine portant le rôle du client `candidat-service`. Un jeton *Client Credentials* de `gateway` seul n’a pas ce rôle et sera refusé par Candidat.

### Sans jeton : refus d’accès

```http
GET http://localhost:8081/api/candidates
```

Résultat attendu : **401 Unauthorized**.

### Avec Amine (`user`) : lecture autorisée, écriture refusée

```http
GET http://localhost:8081/api/candidates
```

Résultat attendu : **200 OK** (la liste peut être vide).

```http
POST http://localhost:8081/api/candidates
Content-Type: application/json

{"firstname":"Test","lastname":"Atelier","email":"test.atelier@example.com"}
```

Résultat attendu : **403 Forbidden**.

### Avec Ahmed (`admin`) : écriture autorisée

Envoyez le même `POST` avec le jeton d’Ahmed. Résultat attendu : **201 Created** avec le candidat créé.

## 5. Captures à ranger

Enregistrer les captures non retouchées dans `ateliers/atelier7-keycloak-microservice/docs/images/`, avec les noms suivants :

1. `01-client-general-settings.png` — identifiant et création du client.
2. `02-client-capability-config.png` — authentification client et flux activés.
3. `03-client-roles.png` — rôles `user` et `admin`.
4. `04-ahmed-admin-role.png` — rôle `admin` d’Ahmed.
5. `05-amine-user-role.png` — rôle `user` d’Amine.
6. `06-unauthenticated-401.png` — appel sans jeton.
7. `07-amine-read-200.png` — lecture avec Amine.
8. `08-amine-write-403.png` — écriture refusée à Amine.
9. `09-ahmed-write-201.png` — écriture autorisée à Ahmed.

Avant chaque capture, vérifier qu’aucun mot de passe, secret client, jeton d’accès ou jeton de rafraîchissement n’est visible.

### Captures déjà réalisées

**Client créé**

![Client candidat-service créé](docs/images/01-client-general-settings.png)

**Options d’authentification**

![Configuration des capacités du client candidat-service](docs/images/02-client-capability-config.png)

**Rôles du client**

![Rôles admin et user du client candidat-service](docs/images/03-client-roles.png)

**Rôle admin attribué à Ahmed**

![Rôle admin du client candidat-service attribué à Ahmed](docs/images/04-ahmed-admin-role.png)

**Rôle user attribué à Amine**

![Rôle user du client candidat-service attribué à Amine](docs/images/05-amine-user-role.png)

**Accès sans jeton**

![401 Unauthorized sans jeton](docs/images/06-unauthenticated-401.png)

**Lecture autorisée avec Amine**

![200 OK pour la lecture avec Amine](docs/images/07-amine-read-200.png)

**Écriture refusée avec Amine**

![403 Forbidden pour la création avec Amine](docs/images/08-amine-write-403.png)

**Création autorisée avec Ahmed**

![201 Created pour la création avec Ahmed](docs/images/09-ahmed-write-201.png)
