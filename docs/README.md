# Documentation du système Boulangerie

Cette documentation décrit le système réellement implémenté. Les sources de vérité sont le code, les migrations Flyway, les tests et Swagger UI.

## Produit

| Document | Contenu |
| --- | --- |
| [Projet](product/project-brief.md) | Problème, acteurs, objectifs, périmètre, contraintes et succès |
| [Exigences](product/requirements.md) | Besoins fonctionnels, règles de qualité et traçabilité |
| [Glossaire et règles](product/glossary.md) | Terminologie métier, flux, états, règles et formules |

## Architecture

| Document | Contenu |
| --- | --- |
| [Vue d'ensemble](architecture/README.md) | Contexte, déploiement, modules, événements, tactiques et dette |
| [Attributs qualité](architecture/quality-attributes.md) | Priorités et scénarios mesurables |
| [Décisions ADR](architecture/architecture-decisions/ADR-index.md) | Historique complet des décisions |
| [Modèle de domaine](architecture/domain/domain-model.md) | Entités métier, agrégats, invariants et relations |
| [Carte des modules](architecture/domain/module-map.md) | Responsabilités, dépendances et frontières |
| [Modèle de données](architecture/data/data-model.md) | PostgreSQL, tables, contraintes, index et migrations |
| [Propriété des données](architecture/data/data-ownership.md) | Ownership logique et accès inter-modules |
| [Sécurité](architecture/security/security-design.md) | Actifs, identité, autorisation, données et menaces |
| [Résilience](architecture/security/resilience.md) | Dépendances, défaillances et reprise |
| [Contrats d'intégration](architecture/integration/integration-contracts.md) | REST, rôles, événements, compatibilité et erreurs |
| [Déploiement](architecture/operations/deployment.md) | Environnement, CI/CD, configuration, migrations et rollback |
| [Runbook](architecture/operations/runbook.md) | Sauvegarde, supervision, incidents et opérations |
| [Stratégie de test](architecture/testing/architecture-test-strategy.md) | Tests, fitness functions et critères de sortie |
| [Registre des risques](architecture/risks/risk-register.md) | Contraintes, risques, hypothèses et décisions |

## Diagrammes

| Niveau | Fichier |
| --- | --- |
| C4 contexte | [c4-context.mmd](architecture/diagrams/c4-context.mmd) |
| C4 conteneurs | [c4-container.mmd](architecture/diagrams/c4-container.mmd) |
| C4 composants | [c4-components.mmd](architecture/diagrams/c4-components.mmd) |
| Déploiement | [deployment.mmd](architecture/diagrams/deployment.mmd) |

## Sources de vérité

Quand les documents diffèrent du code ou de la configuration, appliquer cet ordre :

1. Code, migrations Flyway et tests.
2. Swagger UI pour les contrats HTTP actuellement exposés.
3. Les documents d'architecture et d'exploitation de ce dossier.
4. Le README pour le démarrage général et les objectifs.

Mettre à jour les documents concernés après toute évolution des modules, du modèle de données, des rôles, des contrats ou du déploiement.
