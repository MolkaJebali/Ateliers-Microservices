# Atelier 5 — RabbitMQ : notifications Job–Candidat

Lorsqu’une offre est créée dans Job, le service publie un message texte dans la file durable `jobQueue`. Le service Candidat déclare cette file, consomme les messages et affiche les notifications dans sa console.

## Pré-requis

- RabbitMQ est démarré localement : AMQP `localhost:5672`, interface d’administration `http://localhost:15672` (`guest` / `guest` par défaut).
- Démarrer les services dans cet ordre : Eureka, Candidat (déclare `jobQueue`), puis Job.

## Vérification

Créer une catégorie puis une offre via Job, par exemple `POST http://localhost:8082/api/jobs` :

```json
{
  "name": "Développeur Java",
  "description": "Développement de microservices",
  "available": true,
  "date": "2026-11-16",
  "categoryId": 1
}
```

La console Job confirme l’envoi de `Nouvelle offre disponible : Développeur Java`. La console Candidat affiche la notification consommée. Si Candidat est arrêté après la déclaration de la file, les nouveaux messages peuvent rester en attente dans RabbitMQ jusqu’à son redémarrage.

Validation locale : Job a publié `Nouvelle offre disponible : Test RabbitMQ 20261128` après la création de l'offre ID 3 ; une instance Candidat a reçu le même message depuis `jobQueue`.

![Publication de la notification RabbitMQ par Job](docs/images/rabbitmq-job-published.png)

![Réception de la notification RabbitMQ par Candidat](docs/images/rabbitmq-candidat-consumed.png)

Cette démonstration utilise un `String` et l’exchange par défaut. La sauvegarde en base et la publication ne forment pas une transaction atomique. Les tests d’intégration remplacent le producteur par un mock et désactivent le listener afin de ne pas dépendre d’un broker local.
