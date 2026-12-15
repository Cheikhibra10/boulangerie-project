# Stratégie de test

## Niveaux

| Niveau | Vérification |
| --- | --- |
| Unitaire | Calculs purs, règles de paie, transformations et validations |
| Intégration | Contrats JPA, modules Spring, PostgreSQL via Testcontainers |
| API | Autorisations, statuts HTTP, règles métier et contrats Swagger |
| Architecture | Dépendances Spring Modulith et absence de cycles |
| Conteneur | Construction Docker et démarrage de l'application |

## Commandes

```bash
scripts/verify.sh
scripts/verify.sh --docker
```

La CI exécute `mvn verify` puis construit l'image Docker pour les pushes et pull requests.

## Fonctions de fitness actuelles

| Règle | Contrôle |
| --- | --- |
| Aucun cycle entre modules | `ModuleDependencyCycleTest` |
| Frontières des modules conformes | `BoulangerieModularityTest` |
| Documentation Modulith cohérente | `BoulangerieDocumentationTest` |
| Schéma Flyway conforme aux entités | `ddl-auto=validate` au démarrage |
| Règles RH testables sans I/O | Tests des calculateurs purs |
| Règles financières testables sans I/O | Tests unitaires de caisse, périodes, ventes et achats |

## Critères avant fusion

- Tests unitaires et d'intégration verts.
- Vérifications de modularité vertes.
- Aucun conflit de dépendance ou migration non validée.
- Contrats Swagger, rôles et documentation mis à jour.
- Tests des opérations financières concernées.
