# Atelier 4 — OpenFeign : communication synchrone Job–Candidat

Le service Candidat utilise un client HTTP déclaratif OpenFeign pour appeler le service Job. Les objets `JobDTO` reçus de Job ne sont pas persistés dans Candidat.

## Endpoints Candidat

| Méthode | URL | Fonction |
|---|---|---|
| `GET` | `/api/candidates/jobs` | Lister les offres retournées par Job |
| `GET` | `/api/candidates/jobs/{jobId}` | Lire une offre |
| `POST` | `/api/candidates/{candidateId}/favorite-jobs/{jobId}` | Ajouter une offre existante aux favoris |
| `GET` | `/api/candidates/{candidateId}/favorite-jobs` | Récupérer les offres favorites |

Les favoris sont des identifiants `Long` stockés côté Candidat dans une collection JPA. Le service Job reste la source des données détaillées et une offre inconnue renvoie `404`.

## Lancement et vérification

1. Démarrer Eureka, puis Job sur `8082` et Candidat sur `8081`.
2. Créer au moins une catégorie et une offre dans Job, puis un candidat dans Candidat.
3. Tester les deux endpoints de consultation des offres, puis ajouter un favori et lire la liste :

```text
GET  http://localhost:8081/api/candidates/jobs
GET  http://localhost:8081/api/candidates/jobs/1
POST http://localhost:8081/api/candidates/1/favorite-jobs/1
GET  http://localhost:8081/api/candidates/1/favorite-jobs
```

Le client Feign cible `http://localhost:8082`, conformément à la structure originale de l’atelier. Les tests d’intégration remplacent ce client distant par un mock afin de rester indépendants des services en cours d’exécution.

Preuve de l'appel OpenFeign depuis Candidat : la liste d'offres renvoyée par Job contient l'offre de test `Offre test OpenFeign 20261128 1811` (ID 1).

![Liste des offres Job récupérée par Candidat avec OpenFeign](docs/images/openfeign-jobs-list.png)

La consultation d'une offre par son identifiant passe également par OpenFeign.

![Détail de l'offre Job ID 1 récupéré par Candidat avec OpenFeign](docs/images/openfeign-job-by-id.png)

Enfin, l'offre Job ID 1 est ajoutée aux favoris du candidat ID 1 et apparaît dans sa liste.

![Offre Job ID 1 dans les favoris du candidat ID 1](docs/images/openfeign-favorite-jobs.png)
