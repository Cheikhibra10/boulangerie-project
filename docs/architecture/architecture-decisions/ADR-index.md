# Journal des décisions d'architecture (ADR)

Chaque entrée décrit une décision **observée dans le code**, son contexte et ses conséquences. Les décisions sont numérotées ; une décision remplacée n'est pas supprimée mais marquée « Remplacée par ADR-xxx ».

| ADR | Titre | Statut |
| --- | --- | --- |
| [001](#adr-001--monolithe-modulaire-plutôt-que-microservices) | Monolithe modulaire plutôt que microservices | Accepté |
| [002](#adr-002--identité-déléguée-à-keycloak) | Identité déléguée à Keycloak | Accepté |
| [003](#adr-003--événements-transactionnels-pour-les-effets-de-bord) | Événements transactionnels pour les effets de bord | Accepté |
| [004](#adr-004--références-entre-modules-par-identifiant) | Références entre modules par identifiant | Accepté |
| [005](#adr-005--flyway-et-validation-du-schéma) | Flyway et validation du schéma | Accepté |
| [006](#adr-006--audit-automatique-et-non-bloquant) | Audit automatique et non bloquant | Accepté |
| [007](#adr-007--verrouillage-optimiste-ciblé) | Verrouillage optimiste ciblé | Accepté |
| [008](#adr-008--arithmétique-décimale-et-quantités-à-trois-décimales) | Arithmétique décimale et quantités à trois décimales | Accepté |
| [009](#adr-009--stock-suivi-dans-lunité-dachat) | Stock suivi dans l'unité d'achat | Accepté |
| [010](#adr-010--moteur-de-paie-pur-en-minutes-entières) | Moteur de paie pur, en minutes entières | Accepté |
| [011](#adr-011--pointage-à-lhorloge-du-serveur) | Pointage à l'horloge du serveur | Accepté |
| [012](#adr-012--notifications-ciblées-par-rôle) | Notifications ciblées par rôle | Accepté |
| [013](#adr-013--création-de-comptes-réservée-aux-administrateurs) | Création de comptes réservée aux administrateurs | Accepté |
| [014](#adr-014--cors-configurable-profil-prod-et-santé-publique) | CORS configurable, profil `prod` et santé publique | Accepté |
| [015](#adr-015--modules-sans-cycle-garantis-par-un-test) | Modules sans cycle garantis par un test | Accepté |
| [016](#adr-016--conteneur-non-privilégié-et-intégration-continue) | Conteneur non privilégié et intégration continue | Accepté |

---

## ADR-001 · Monolithe modulaire plutôt que microservices

**Contexte.** Une boulangerie a des processus fortement liés (une vente touche le stock, la caisse et le reporting) et une petite équipe.

**Décision.** Une application Spring Boot unique, découpée en modules Spring Modulith (un package de premier niveau par module), avec une seule base PostgreSQL.

**Conséquences.**
- ➕ Transactions ACID entre modules (une vente et son écriture de caisse sont atomiques), déploiement simple, pas de réseau entre modules.
- ➕ Les frontières sont documentées (`package-info.java`) et vérifiées par `BoulangerieModularityTest`.
- ➖ Un seul artefact à mettre à l'échelle ; la discipline de modularité repose sur les tests. L'analyse actuelle montre des [dépendances cycliques](../README.md#9-constats-et-dette-technique) à résorber.

---

## ADR-002 · Identité déléguée à Keycloak

**Contexte.** Gérer des mots de passe et des sessions dans l'application est coûteux et risqué.

**Décision.** Keycloak (OIDC) gère comptes, mots de passe et jetons. L'API est un *resource server* sans état qui valide les JWT et lit les rôles dans `realm_access.roles`. Le compte est créé dans Keycloak par l'API via le client d'administration.

**Conséquences.**
- ➕ Aucun mot de passe en base applicative ; rôles centralisés ; renouvellement et déconnexion standard.
- ➖ Keycloak devient une dépendance d'exploitation (disponibilité, sauvegarde, configuration du realm).
- ➖ L'URL de l'émetteur configurée doit correspondre exactement à celle des jetons.

---

## ADR-003 · Événements transactionnels pour les effets de bord

**Contexte.** Une vente doit créer une écriture de caisse de façon cohérente, mais `ventes` ne doit pas dépendre de la logique interne de `comptabilite`. Les notifications ne doivent jamais partir pour une opération annulée.

**Décision.**
- Les écritures de caisse sont déclenchées par des événements traités en `BEFORE_COMMIT` (même transaction).
- Les notifications et le journal d'audit sont traités en `AFTER_COMMIT`.

**Conséquences.**
- ➕ Cohérence forte entre l'opération métier et la caisse ; aucune notification fantôme.
- ➖ Un échec d'écriture de caisse annule l'opération métier (voulu).
- ➖ Les événements sont synchrones et en mémoire : pas de relecture ni de livraison garantie après redémarrage (acceptable ici, car l'effet critique est dans la transaction).

---

## ADR-004 · Références entre modules par identifiant

**Contexte.** Des clés étrangères entre tous les modules recréeraient le couplage que la modularité cherche à éviter.

**Décision.** Quand un module référence une entité d'un autre module, il stocke son **identifiant** (`produit_id`, `livreur_id`, `caisse_id`, `periode_id`…) sans contrainte SQL ; la vérification d'existence passe par les API `*LookupApi`.

**Conséquences.**
- ➕ Modules indépendants au niveau du modèle ; extraction possible vers un autre schéma.
- ➖ La base ne protège pas contre les identifiants orphelins : l'intégrité dépend des services (liste dans le [modèle de données](../data/data-model.md#5-références-entre-modules-sans-clé-étrangère)).

---

## ADR-005 · Flyway et validation du schéma

**Contexte.** Le schéma doit évoluer de façon reproductible sur tous les environnements.

**Décision.** Flyway gère toutes les évolutions (`V{n}__description.sql`) ; Hibernate est en `ddl-auto=validate`. Les migrations appliquées sont immuables ; une transformation de données précède toujours la suppression des colonnes sources (voir V6).

**Conséquences.**
- ➕ Schéma identique partout ; erreur claire au démarrage si une migration manque.
- ➖ Pas de migration « descendante » : un retour arrière passe par une sauvegarde ou une migration corrective.

---

## ADR-006 · Audit automatique et non bloquant

**Contexte.** Toute modification d'une donnée financière ou RH doit être traçable, sans alourdir chaque service.

**Décision.** Un écouteur JPA sur `AbstractAuditingEntity` publie un `AuditEvent` à chaque création, modification ou suppression ; l'instantané ne contient que les champs scalaires et est calculé tant que l'entité est attachée à la session ; l'écriture de l'`AuditLog` a lieu après commit ; toute erreur d'audit est journalisée sans jamais faire échouer l'opération métier.

**Conséquences.**
- ➕ Couverture automatique de toutes les entités, sans code dans les services.
- ➖ Les relations ne sont pas dans l'instantané ; une panne d'audit passe inaperçue hors des logs.

---

## ADR-007 · Verrouillage optimiste ciblé

**Contexte.** Certaines écritures concurrentes perdues ont un coût métier réel : survente de stock, double fermeture de caisse ou de période.

**Décision.** Colonne `version` (`@Version`) uniquement sur `StockProduit`, `StockIngredient`, `Caisse` et `Periode` (migration V4). Le conflit est renvoyé en HTTP 409.

**Conséquences.**
- ➕ Pas de verrou long ; le conflit est explicite pour le client, qui peut réessayer.
- ➖ Les autres entités restent en « dernière écriture gagnante ».

---

## ADR-008 · Arithmétique décimale et quantités à trois décimales

**Décision.** Tous les montants sont des `BigDecimal` avec une échelle de 2 et un arrondi `HALF_UP` ; les quantités de stock utilisent une échelle de 3. Les constantes sont centralisées dans `FinancialConstants`.

**Conséquences.** Aucun flottant dans les calculs d'argent ; des résultats reproductibles. Les parts du bénéfice (30 % / 70 %) sont aussi des constantes centralisées.

---

## ADR-009 · Stock suivi dans l'unité d'achat

**Contexte.** Un mécanisme de conversion d'unité (`equivalence_stock`) faisait coexister l'unité d'achat (sac, carton…) et une unité de base implicite, source d'erreurs d'interprétation.

**Décision.** Le stock est suivi directement dans l'unité d'achat de l'ingrédient. La migration V6 reconvertit les quantités de stock et de recettes existantes **avant** de supprimer la colonne.

**Conséquences.** Modèle plus simple et sans ambiguïté ; les valeurs monétaires ne changent pas. Les recettes expriment leurs quantités dans l'unité d'achat, avec la farine mesurée en sacs.

---

## ADR-010 · Moteur de paie pur, en minutes entières

**Contexte.** Les règles de paie (majorations, semaine légale, nuit, jours fériés) changent et doivent être testables sans base de données.

**Décision.** Le calcul est isolé dans des classes sans I/O (`WorkHoursCalculator`, `PremiumCalculator`, `AbsenceDeductionCalculator`) paramétrées par un objet `LaborRules` ; toutes les durées sont en **minutes entières** ; l'arrondi monétaire n'a lieu qu'une fois par ligne ; les anomalies de pointage **bloquent** la génération du bulletin au lieu d'être ignorées ; les heures supplémentaires sont payées en entier avec leur majoration, les majorations de nuit et de jour férié en supplément.

**Conséquences.**
- ➕ Règles lisibles, testables, modifiables à un seul endroit ; pas de dérive d'arrondi.
- ➖ Les règles sont actuellement des valeurs du code (`LaborRules.senegal()`), pas des données versionnées par période.

---

## ADR-011 · Pointage à l'horloge du serveur

**Contexte.** Le pointage détermine la paie ; permettre à un client de choisir l'heure ou le jour permettrait de gonfler les heures.

**Décision.** En libre-service, l'arrivée et le départ utilisent l'horloge du serveur, pour le jour courant. Seuls `MANAGER` et `ADMIN` peuvent saisir ou corriger une heure. Un service de nuit est porté par l'indicateur explicite `departLendemain`.

**Conséquences.** Le pointage est fiable ; une correction passe obligatoirement par un responsable (et est tracée par l'audit).

---

## ADR-012 · Notifications ciblées par rôle

**Contexte.** Toutes les notifications (montants de ventes, achats, dépenses, versements) étaient diffusées sur un topic commun et listées pour tout utilisateur authentifié, qui pouvait aussi toutes les effacer. Un caissier voyait donc les opérations de la direction.

**Décision.**
- Chaque notification porte une **audience** (rôles autorisés), définie en un seul endroit (`NotificationAudience`). Un type inconnu est réservé à `ADMIN` et `MANAGER`.
- L'état « lu » est suivi **par utilisateur**.
- Diffusion sur un **topic par rôle** (`/topic/notifications/{ROLE}`) ; un intercepteur n'autorise l'abonnement qu'aux rôles de l'utilisateur et interdit toute publication cliente sur `/topic/**`.
- Vider les notifications est réservé à `ADMIN` et `MANAGER`.

**Conséquences.**
- ➕ Principe du moindre privilège ; fin des fuites de montants ; lecture personnelle.
- ➖ **Changement incompatible** pour les clients WebSocket : ils doivent s'abonner aux topics de leurs rôles au lieu de `/topic/notifications`.
- ➖ L'état reste en mémoire (une seule instance, voir la dette restante).

---

## ADR-013 · Création de comptes réservée aux administrateurs

**Contexte.** `POST /api/v1/auth/register` était accessible sans authentification et attribuait le rôle demandé dans le corps de la requête : n'importe qui pouvait créer un compte administrateur.

**Décision.** La route exige le rôle `ADMIN` (`@PreAuthorize`) et n'est plus dans la liste des routes publiques, qui se limite à `login`, `refresh` et `logout`. Le premier administrateur est créé dans Keycloak ; l'application le synchronise automatiquement à sa première requête.

**Conséquences.**
- ➕ Plus d'élévation de privilège anonyme.
- ➖ Il n'y a plus d'inscription publique : tout nouveau compte passe par un administrateur.

---

## ADR-014 · CORS configurable, profil `prod` et santé publique

**Contexte.** Aucun CORS n'était défini, les origines WebSocket étaient ouvertes à tous, Swagger restait actif partout et le healthcheck du conteneur recevait un 401.

**Décision.**
- `boulangerie.cors.allowed-origins` (env `CORS_ALLOWED_ORIGINS`) pilote le CORS REST **et** les origines WebSocket. Vide : aucun accès inter-origines côté REST et comportement WebSocket inchangé (un JWT reste exigé).
- Le profil `prod` désactive Swagger / OpenAPI et le SQL dans les logs.
- `/actuator/health` est publique et ne renvoie que le statut.

**Conséquences.**
- ➕ Sécurité par configuration, sans changement de comportement par défaut ; healthcheck fonctionnel.
- ➖ En production, il faut penser à définir l'origine du frontend et à activer le profil `prod`.

---

## ADR-015 · Modules sans cycle garantis par un test

**Contexte.** L'analyse des `import` montrait six modules en cycle, alors que `BoulangerieModularityTest` réussissait : la vérification des dépendances déclarées ne détectait pas la boucle. L'essentiel venait d'**imports inutilisés** (111, dans 74 fichiers) laissés après le passage de relations JPA à de simples identifiants, qui créaient des dépendances fantômes.

**Décision.**
- Supprimer ces imports inutiles (aucun effet sur le comportement).
- Ajouter `ModuleDependencyCycleTest` : il construit le graphe des modules à partir des `import` et échoue s'il contient un cycle ; il vérifie aussi que `shared` et `notifications` ne dépendent d'aucun module métier. Il ne dépend pas de la version de l'API Spring Modulith.

**Conséquences.**
- ➕ Graphe sans cycle (29 dépendances, 7 couches), protégé par le build.
- ➖ Le test ne voit que les dépendances par `import` ; un couplage par réflexion ou par chaîne de caractères lui échappe.
- ➖ Des dépendances fortes subsistent (accès directs aux modèles et repositories d'autres modules) : elles font partie de la dette restante.

---

## ADR-016 · Conteneur non privilégié et intégration continue

**Contexte.** L'image s'exécutait en root, sans réglage mémoire, et rien n'exécutait les tests automatiquement.

**Décision.**
- L'image crée un utilisateur système `app` et lance l'application avec lui ; la JVM utilise `-XX:MaxRAMPercentage=75` et s'arrête en cas de manque de mémoire (`ExitOnOutOfMemoryError`) pour que l'orchestrateur la relance.
- Un workflow GitHub Actions exécute `mvn verify` (tests, Testcontainers, vérification de modularité) et construit l'image Docker à chaque push et pull request.

**Conséquences.**
- ➕ Surface d'attaque réduite en cas de compromission ; régressions détectées avant la fusion.
- ➖ Le job de tests exige Docker (disponible sur les runners GitHub) ; la durée du pipeline augmente de quelques minutes.
