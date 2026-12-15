# ADR-0002: PostgreSQL avec Flyway

- Status: Accepted
- Date: 2026-12-12
- Decision owner: Équipe produit / architecture
- Related requirements: O-02, FR-STO, FR-COM
- Related ADRs: ADR-0001

## 1. Context

Les données financières, stocks, ventes, achats, abonnements et paie doivent rester cohérentes entre elles. Une vente, un mouvement de stock, une écriture de caisse ou une clôture peut dépendre de plusieurs tables et doit pouvoir échouer sans laisser de modification partielle.

Le modèle contient des relations fortes, des montants décimaux, des contraintes d'unicité, des verrouillages optimistes et des périodes métier. Le schéma doit évoluer de manière reproductible entre les environnements locaux, les tests et la production.

Hibernate ne doit pas être responsable de l'évolution du schéma : l'application doit démarrer avec un schéma connu, validé et traçable.

### Scope

Cette décision couvre le moteur de données transactionnel, le mécanisme de migration du schéma, la validation JPA au démarrage et les pratiques de sauvegarde nécessaires aux données applicatives.

Elle ne définit pas la stratégie de sauvegarde détaillée d'une infrastructure particulière ni l'implémentation d'un éventuel stockage analytique séparé.

Elle ne couvre pas les décisions qui pourraient dériver du moteur PostgreSQL : réplication, haute disponibilité, stockage objet, chiffrage des volumes ou partitionnement. Ces sujets sont des implémentations opératoires d'une base choisie, pas des arguments pour changer de modèle de données.

### Assumptions

- Les données financières, stock, vente, achat, abonnement et paie seront principalement relationnelles.
- Les modifications métier peuvent être validées dans des transactions PostgreSQL locales.
- Les environnements disposent d'une connectivité stable vers PostgreSQL et d'un processus de déploiement pouvant appliquer Flyway avant l'ouverture du trafic.
- Une restauration peut être effectuée sur une copie suffisamment représentative pour vérifier les données et les migrations.
- Les cycles de données doivent rester reproductibles : une migration doit être applicable depuis un schéma connu, pas dépendre d'un état manuel obtenu sur la machine d'un développeur.

### Constraints

- PostgreSQL doit être en version 15 ou supérieure.
- Les migrations sont stockées dans `src/main/resources/db/migration` et applicables uniquement par Flyway.
- Hibernate utilise `ddl-auto=validate` et ne modifie pas directement le schéma.
- Les montants financiers doivent être représentés avec une précision décimale.

### Quality attributes

La décision privilégie l'intégrité des données, la cohérence transactionnelle, la reproductibilité, la traçabilité des migrations, la testabilité et la portabilité entre Docker/PaaS.

Les exigences sont ordonnées ainsi : les données financières ne doivent pas être incohérentes ; le schéma doit être reproduit sans intervention humaine ; les migrations doivent être testables ; l'exploitation doit rester compatible avec les environnements du projet.

### Non-goals

- Fournir un mode schéma flexible ou sans schéma pour toutes les données.
- Remplacer PostgreSQL par plusieurs bases spécialisées sans preuve de besoin.
- Automatiser une haute disponibilité, une réplication globale ou une procédure propriétaire de sauvegarde dans ce document.

### Decision statement

**Dans le contexte actuel, PostgreSQL est le système de référence des données relationnelles transactionnelles, et Flyway est le seul mécanisme autorisé pour faire évoluer son schéma.**

Cette décision signifie qu'une colonne, une contrainte, une vue ou un index ne sont pas « simplement générés » par Hibernate. Ils sont décrits dans une migration versionnée, appliqués dans l'ordre, historisés par Flyway et vérifiés par Hibernate au démarrage. Une différence JPA/schéma est donc une erreur de livraison, pas une divergence silencieuse.

### Thesis

La thèse soutenue est la suivante : **un moteur relationnel transactionnel est nécessaire tant que les invariants métier portent simultanément sur plusieurs entités, les montants utilisent une précision décimale et les données doivent être migrées de manière reproductible**.

Cette thèse ne prétend pas que PostgreSQL est universellement supérieur. Elle soutient que ses garanties correspondent directement aux besoins démontrés, alors que les alternatives analysées déplacent les contraintes vers l'application ou réduisent les capacités nécessaires en production.

Une contre-preuve serait un domaine dont les données sont principalement indépendantes, dont les lectures ne nécessitent pas de relations fortes et dont les écritures ne doivent pas être atomiques avec les données financières. À ce stade, il n'est pas établi que tout le système appartient à cette catégorie.

### Evidence and claim chain

- Les exigences O-02, FR-STO, FR-VEN, FR-ACH, FR-ABO et la paie exigent des soldes, des relations, des contraintes ou des périodes cohérentes.
- La stack déclare PostgreSQL 15 ou supérieur, Flyway et des tests avec PostgreSQL Testcontainers.
- Les migrations existantes couvrent le schéma initial, les index, les versions optimistes, l'audit, la paie et les évolutions correctives.
- `ddl-auto=validate` empêche Hibernate de masquer les écarts de schéma et bloque le démarrage lorsqu'ils apparaissent.

Ces éléments établissent une continuité explicite : les règles métier exigent des contraintes ; les contraintes sont mieux garanties dans PostgreSQL ; Flyway rend leur évolution reproductible ; `validate` empêche une entité JPA de prétendre être compatible avec un schéma différent.

La chaîne probante est donc : relations et soldes entre domaines -> intégrité forte nécessaire -> PostgreSQL approprié -> évolutions historiées nécessaires -> Flyway obligatoire -> Hibernate limité à la validation.

### Architecture invariants

- Toute écriture financière ou de stock accepte une transaction PostgreSQL comme unité atomique.
- Aucun objet de schéma applicatif n'est créé, modifié ou supprimé par Hibernate.
- Une migration appliquée est immuable ; toute correction utilise une nouvelle version.
- Une entité JPA et son schéma Flyway doivent rester cohérents dans tous les environnements.
- Les données migrées sont vérifiées avant qu'une colonne source soit supprimée.

## 2. Decision drivers

- Garanties ACID pour les flux financiers et les mouvements de stock.
- Relations, contraintes d'intégrité et index adaptés à un modèle fortement normalisé.
- Calcul précis des montants avec les types décimaux PostgreSQL.
- Reproductibilité des migrations entre développeurs, CI et production.
- Compatibilité Docker, PaaS et PostgreSQL 15 ou supérieur.
- Blocage du démarrage lorsque les entités JPA et le schéma sont incompatibles.

## 3. Options considered

L'évaluation compare uniquement les moteurs compatibles avec les relations, les garanties ACID et l'exploitation envisagée par le projet.

| Critère | PostgreSQL + Flyway | Base NoSQL | Base embarquée |
| --- | --- | --- | --- |
| Cohérence relationnelle | Forte | Faible à moyenne selon le modèle | Forte sur un modèle limité |
| Transactions multi-entités | Forte | Variable selon le moteur | Forte localement |
| Intégrité des montants | `NUMERIC` / `DECIMAL` | Dépend du moteur et du typage applicatif | Dépendante du moteur |
| Migration reproductible | Forte : historiques Flyway | Variable : outils propres au produit | Moyenne : usage local seulement |
| Concurrence multi-utilisateurs | Forte | Forte selon l'architecture | Faible à moyenne |
| Exploitation Docker/PaaS | Forte adéquation | Forte, mais avec une réarchitecture relationnelle | Faible adéquation en production |
| Adéquation au périmètre actuel | Forte | Faible | Faible |

### Option A — PostgreSQL avec Flyway

Benefits:
- Garantit les transactions ACID, les clés étrangères, les contraintes d'unicité et les opérations concurrentes.
- Fournit une arithmétique décimale adaptée aux montants financiers.
- Versionne le schéma avec des migrations reproductibles et historisées.
- Fonctionne avec Docker, les environnements PaaS et Testcontainers.

Costs / risks:
- Nécessite des sauvegardes, une supervision et une gestion des migrations.
- Exige une discipline stricte : les migrations appliquées ne sont jamais modifiées.
- Peut devenir un goulot si le schéma ou les index ne sont pas conçus pour la charge.

### Option B — Base NoSQL

Benefits:
- Offre un schéma plus souple et peut faciliter certains documents ou volumes volumineux.

Costs / risks:
- Compromet les contraintes relationnelles, les jointures et les garanties transactionnelles inter-documents.
- Rend les soldes, les relations stock-finance-période et les migrations de données plus complexes.
- Ne correspond pas au modèle actuel ni aux exigences ACID du projet.

### Option C — Base embarquée

Benefits:
- Simplifie le démarrage local et ne requiert aucun serveur séparé.

Costs / risks:
- Limite les accès concurrents et les capacités de déploiement de production.
- Réduit la portabilité opérationnelle face à PostgreSQL dans Docker/PaaS.
- Ne fournit pas les garanties et les pratiques de supervision nécessaires aux données financières partagées.

## 4. Decision

Utiliser PostgreSQL 15 ou supérieur comme base relationnelle unique et Flyway comme mécanisme exclusif d'évolution du schéma.

Ajouter chaque modification du schéma dans une nouvelle migration sous `src/main/resources/db/migration`. Configurer Hibernate avec `spring.jpa.hibernate.ddl-auto=validate` afin qu'il ne crée, modifie ni supprime jamais automatiquement des objets de base.

## 5. Rationale

PostgreSQL correspond aux relations fortes, aux contraintes et aux transactions requises par les domaines vente, achat, stock, caisse, abonnement et paie. Il permet également de localiser les contrôles d'intégrité dans la base tout en conservant les règles métier dans l'application.

Flyway rend les changements de schéma explicites, ordonnés et vérifiables. Cette combinaison offre une meilleure reproductibilité que l'utilisation de Hibernate pour modifier automatiquement le schéma, surtout lorsqu'une migration doit préserver des données existantes.

Une base NoSQL n'est pas retenue, car elle déplacerait dans le code applicatif une grande partie des contraintes qui doivent être vérifiées conjointement par PostgreSQL, JPA et les tests. Une base embarquée est écartée pour la production, car elle ajoute une impasse opérationnelle au lieu d'une facilité durable : concurrence, sauvegarde, exploitation et séparation environnementale y resteraient moins robustes.

Le coût principal accepté est la discipline de migration. Ce coût est inférieur au risque d'un schéma mutable, non historique ou divergent entre les environnements.

La position ne consiste pas à affirmer que tous les contrôles doivent vivre dans PostgreSQL. Les règles contextualisées restent dans l'application ; la base garantit les propriétés impossibles ou dangereuses à laisser entièrement entre les mains du code, comme l'unicité, la référence valide, la contrainte de clôture ou l'impossibilité d'une écriture partielle.

### Anticipated objections

- **« Flyway impose des migrations rigides. »** Réponse : l'immuabilité empêche précisément la dérive entre environnements ; les migrations correctives restent possibles via une nouvelle version.
- **« Une base NoSQL serait plus simple à faire évoluer. »** Réponse : sa souplesse ne compense pas le transfert vers l'application des contraintes relationnelles, des garanties inter-documents et de la précision financière.
- **« PostgreSQL est un goulot unique. »** Réponse : c'est un coût réel, mais il est justifié tant que les domaines partagent transactions, périodes et données de référence. La séparation doit être motivée par une mesure, pas anticipée.

## 6. Consequences

### Positive

- Les flux qui modifient plusieurs tables peuvent utiliser une même transaction ACID.
- Les contraintes, index, clés étrangères et historiques sont gérés de manière durable et auditables.
- Chaque déploiement applique les mêmes migrations dans le même ordre.
- L'écart entre JPA et PostgreSQL est détecté au démarrage plutôt qu'en traitement.

### Negative / accepted trade-offs

- Une modification du schéma doit être réalisée dans une migration nouvelle et vérifiable.
- Les fichiers déjà appliqués doivent rester immuables.
- Les migrations correctives nécessitent une planification compatible avec les données existantes.
- Le stockage partagé impose une stratégie de sauvegarde, de restauration, de supervision et de capacité.

### Risks and mitigations

- **Perte ou reprise imparfaite des migrations.** La base peut être restaurée à un état qui ne correspond pas à la prochaine migration prévue. Mitigation : sauvegarder avant une migration sensible, tester sur une copie représentative, vérifier `flyway_schema_history` et conserver un historique de restauration.
- **Migration corrective sur des données incompatibles.** Une nouvelle contrainte peut échouer si des doublons ou des valeurs invalides existent déjà. Mitigation : profiler les données, corriger les anomalies avec une migration versionnée, ajouter la contrainte ensuite et tester sur un extrait représentatif.
- **Écart JPA/schéma.** L'application peut démarrer avec des entités différentes du schéma réel. Mitigation : exécuter `ddl-auto=validate` dans tous les profils et faire échouer le démarrage sur toute table, colonne ou relation absente.
- **Index absent ou requête mal conçue.** Une architecture correcte en données peut rester lente sans index adapté. Mitigation : mesurer les requêtes, conserver les plans d'exécution, puis ajouter ou remplacer des index par une migration nouvellement versionnée.
- **Modification d'une migration déjà appliquée.** Modifier un fichier historique peut produire des bases différentes selon l'ordre de déploiement. Mitigation : protéger les fichiers versionnés et créer une migration corrective indépendante.
- **Disponibilité ou sauvegarde insuffisantes.** La disponibilité du moteur ne garantit pas la récupérabilité des données. Mitigation : définir la fréquence de sauvegarde, tester la restauration, surveiller l'espace disque et documenter les responsabilités opérationnelles.

## 7. Validation

- Vérifier que Flyway inscrit chaque migration appliquée dans `flyway_schema_history` et qu'une nouvelle migration reprend sur un schéma frais.
- Vérifier les contraintes, clés étrangères, index et versions de verrouillage optimiste dans PostgreSQL.
- Exécuter les tests d'intégration avec PostgreSQL Testcontainers afin de valider les entités JPA contre `ddl-auto=validate`.
- Tester un rollback métier sur une opération multi-table : aucune modification intermédiaire ne doit rester après l'échec.
- Exécuter une sauvegarde puis une restauration sur un environnement non productif avant la mise en production.
- Mesurer les migrations sur des volumes représentatifs et vérifier que les commandes longues disposent d'une procédure de reprise.

**Critères d'acceptation :** toutes les migrations sont appliquées une seule fois dans l'ordre, un schéma recréé est identique au schéma attendu, le démarrage échoue sur toute divergence JPA/schéma, les opérations financières échouées ne conservent aucune écriture partielle et la restauration est vérifiée sur une copie saine.

**Preuve de validité :** introduire volontairement une colonne absente ou une migration déjà modifiée doit provoquer une détection visible. À défaut, la validation n'est pas un garde-fou fiable.

## 8. Revisit conditions

Reconsidérer cette décision lorsqu'au moins l'un des critères suivants devient réel :

- Une mesure reproductible confirme que PostgreSQL ne respecte plus les objectifs de latence ou de capacité après optimisation des requêtes, index, ressources et sauvegardes.
- Une exigence vérifiée impose l'isolement physique, la résidence géographique ou l'autonomie opérationnelle incompatible avec une base unique.
- Un stockage spécialisé apporte un avantage mesurable pour un cas identifié, comme l'analytique volumineux ou une rétention temporelle, après comparaison avec les coûts de synchronisation.
- Deux déploiements successifs montrent que les migrations bloquent les objectifs de disponibilité ou dépassent la fenêtre opérationnelle malgré les procédures compatibles.
- Les frontières métier introduisent des garanties de cohérence distribuées qu'une transaction PostgreSQL locale ne peut plus fournir.

**Protocole de revue :** comparer deux scénarios représentatifs sur copies des données, inclure les coûts de sauvegarde, migration, supervision et synchronisation, puis documenter l'option retenue par une nouvelle ADR ou par la révocation explicite de cette décision.
