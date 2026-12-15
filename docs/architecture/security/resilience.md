# Conception de résilience

## Dépendances critiques

| Dépendance | Impact d'une panne | Réponse actuelle |
| --- | --- | --- |
| PostgreSQL | Impossible de persister ou lire l'activité | Transactions, Flyway, sauvegardes, restauration |
| Keycloak | Authentification indisponible | Réseau dédié, sauvegarde de sa base, URL d'émetteur contrôlée |
| Cloudinary | Les images ne peuvent pas être stockées | Usage optionnel mais erreur explicitement journalisée |
| Application | Arrêt de toutes les fonctions | Déploiement conteneur, health check, retour arrière de l'image |

## Comportements traités

- `409` pour les conflits de verrouillage optimiste sur les stocks, caisses et périodes.
- `429` pour la limitation des tentatives de connexion.
- Écriture comptable atomique avec les opérations de vente ou de versement.
- Notification uniquement après validation de la transaction.
- Échec d'une migration : le fichier appliqué n'est jamais modifié ; restaurer puis corriger par une nouvelle migration.

## Limites connues

L'application fonctionne en une seule instance. Les compteurs de connexion, notifications, états temps réel et certaines ressources restent en mémoire. Une instance supplémentaire n'est pas prise en charge sans évolution du stockage partagé et des mécanismes distribués.

## Tests de reprise

- Restaurer la base sur une base distincte avant toute migration sensible.
- Vérifier `flyway_schema_history` après déploiement.
- Tester les doubles livraisons et les opérations réessayées sur les endpoints financiers.
- Vérifier qu'un paiement échoué ne laisse ni vente ni mouvement de caisse incomplet.
