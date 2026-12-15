# Registre des contraintes et risques

## Contraintes

| ID | Contrainte | Type | Impact | Réponse |
| --- | --- | --- | --- | --- |
| C-001 | Java 21 / Spring Boot 3.4 / PostgreSQL | Technique | Compatibilité build/runtime | Versions fixées dans Maven, Docker et migrations |
| C-002 | Keycloak externalisé | Technique/exploitation | Dépendance d'identité | Sauvegarde, URLs cohérentes, monitoring |
| C-003 | Une seule instance applicative | Infrastructure | Pas d'échelle horizontale | Ne pas multiplier les instances avant stockage partagé |
| C-004 | Monolithe modulaire | Architecture | Couplage interne possible | Tests de modularité et revue d'imports |
| C-005 | Fuseau `Africa/Dakar` | Métier | Pointage et périodes | Horloge serveur et configuration unique |
| C-006 | Frontend hors dépôt | Organisationnel | Contrats à synchroniser | Swagger, liens de compatibilité et tests |

## Risques

| ID | Risque | Probabilité | Impact | Mitigation | Propriétaire | Statut |
| --- | --- | --- | --- | --- | --- | --- |
| R-001 | Identifiants orphelins inter-modules | Moyenne | Élevé | Lookups, vérifications service, tests | Backend | Ouvert |
| R-002 | Panne Keycloak | Moyenne | Élevé | Sauvegarde, alerte, configuration émetteur | Exploitation | Ouvert |
| R-003 | Perte notifications au redémarrage | Élevée | Moyen | Persistance JPA/Redis selon configuration | Backend | Accepté |
| R-004 | Conflit Flyway | Faible | Élevé | Sauvegarde, migration additive, validation | Exploitation | Contrôlé |
| R-005 | Couplage finance/reporting | Élevée | Moyen | Exposition d'API internes progressives | Architecture | Ouvert |
| R-006 | Règles de paie obsolètes | Moyenne | Élevé | Validation métier, tests, versionnement futur | RH | Ouvert |
| R-007 | CORS mal configuré | Moyenne | Élevé | Origines exactes, tests navigateur | Exploitation | Contrôlé |
| R-008 | Sauvegarde non restaurée | Moyenne | Élevé | Restauration régulière sur base séparée | Exploitation | Ouvert |
| R-009 | Extension horizontale prématurée | Faible | Élevé | Externaliser stateful composants | Architecture | Ouvert |

## Hypothèses

| Hypothèse | Validation | Décision |
| --- | --- | --- |
| La charge reste compatible avec une instance | Mesures de charge | Échelle verticale ou horizontale |
| Tous les modes de paiement suivent la même caisse | Validation comptable | Clarifier la règle du solde théorique |
| Les utilisateurs maîtrisent les clôtures mensuelles | Tests métier et formation | Maintenir le runbook |
