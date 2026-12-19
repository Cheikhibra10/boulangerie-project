# Architecture

Ce document décrit l'architecture du système : contexte, déploiement, découpage en modules, communication par événements, patrons de conception, mécanismes transverses et constats. Les diagrammes utilisent [Mermaid](https://mermaid.js.org/) et s'affichent directement sur GitHub.

## Sommaire

2. [Vue contexte](#2-vue-contexte)
3. [Vue déploiement](#3-vue-déploiement)
4. [Modules et dépendances](#4-modules-et-dépendances)
5. [Événements métier](#5-événements-métier)
6. [Structure interne d'un module et patrons de conception](#6-structure-interne-dun-module-et-patrons-de-conception)
7. [Mécanismes transverses](#7-mécanismes-transverses)
8. [Tactiques par attribut de qualité](#8-tactiques-par-attribut-de-qualité)
9. [Constats et dette technique](#9-constats-et-dette-technique)

---

## 1. Objectifs et contraintes

| Objectif | Traduction technique |
| --- | --- |
| Un système unique pour toute la boulangerie (production, vente, stock, achat, abonnements, livraison, finance, RH) | Monolithe modulaire, une seule base de données |
| Équipe réduite, évolutions fréquentes | Un seul artefact à déployer ; modules aux frontières contrôlées par des tests |
| Cohérence comptable stricte (argent, stock) | Transactions ACID, écritures de caisse dans la transaction métier, verrouillage optimiste |
| Traçabilité de toute modification | Audit JPA automatique + journal d'audit |
| Identité et droits centralisés | Keycloak (OIDC), rôles de realm, contrôle par méthode |
| Contexte local | Fuseau `Africa/Dakar`, droit du travail sénégalais, messages en français |

**Contraintes** : Java 21, Spring Boot 3.4, PostgreSQL, Keycloak ; déploiement par conteneur Docker ; pas de bus de messages externe.

---

## 2. Vue contexte

```mermaid
flowchart TB
    subgraph Acteurs
        A[Administrateur]
        M[Manager]
        C[Caissier]
        G[Gestionnaire de production]
    end

    F["Application cliente<br/>(frontend, Swagger UI)"]

    subgraph SI["Système Boulangerie"]
        API["API Boulangerie<br/>Spring Boot 3.4 / Java 21<br/>REST + WebSocket"]
    end

    DB[(PostgreSQL)]
    KC["Keycloak<br/>identités, rôles, jetons"]
    CL["Cloudinary<br/>images des produits"]

    A --> F
    M --> F
    C --> F
    G --> F
    F -->|"HTTPS · REST + JWT"| API
    F -->|"STOMP /ws"| API
    API -->|"JDBC"| DB
    API -->|"validation des JWT · API d'administration"| KC
    API -->|"API d'upload"| CL
    F -->|"connexion (jeton)"| KC
```

| Acteur | Responsabilités principales |
| --- | --- |
| **Administrateur** | Accès complet, audit, gestion des utilisateurs |
| **Manager** | Référentiels, achats, abonnements, livreurs, comptabilité, RH, reporting |
| **Caissier** | Ventes en boutique, caisse, pointage |
| **Gestionnaire de production** | Production, stocks, consultation des référentiels de fabrication |

---

## 3. Vue déploiement

```mermaid
flowchart LR
    U[Navigateur / client]

    subgraph Compose["Docker Compose"]
        APP["app<br/>Spring Boot<br/>:8080"]
        PG[("postgres:16<br/>:5432")]
        KC["keycloak:26<br/>:9095 vers 8080"]
    end

    CL[Cloudinary]

    U -->|"API"| APP
    U -->|"connexion"| KC
    APP -->|"JDBC"| PG
    KC -->|"JDBC"| PG
    APP -->|"JWT, admin REST"| KC
    APP -->|"HTTPS"| CL
```

- **Image** : build multi-étapes (Maven 3.9.9 / JDK 21 puis JRE 21), port `8080`, exécutée par un **utilisateur non privilégié**, JVM dimensionnée par `-XX:MaxRAMPercentage=75`.
- **Configuration** : exclusivement par variables d'environnement (12-factor) ; le port est surchargeable par `PORT` (compatible PaaS).
- **Base** : une base `boulangerie` pour l'application et une base `keycloak` pour Keycloak, dans la même instance PostgreSQL du Compose (la seconde est créée par `docker/postgres-init/01-keycloak-db.sql` à la première initialisation du volume).
- **Instance unique** : l'application est conçue pour tourner en **une seule instance** (voir les [constats](#9-constats-et-dette-technique)).

---

## 4. Modules et dépendances

L'application est un **monolithe modulaire** [Spring Modulith](https://spring.io/projects/spring-modulith). Chaque package de premier niveau sous `com.boulangerie` est un module.

### 4.1 Responsabilités

| Module | Responsabilité | Contrat public (`api`) |
| --- | --- | --- |
| `shared` | Noyau commun : sécurité, audit, exceptions, pagination, WebSocket, spécifications de recherche, types monétaires | — (dépendance autorisée de tous) |
| `administration` | Référentiels, utilisateurs, authentification Keycloak, images | `ProduitApi`, `ProduitLookupApi`, `LivreurLookupApi`, `UtilisateurLookupApi` |
| `stocks` | Stocks d'ingrédients et de produits finis, mouvements, instantanés | `StockManagement`, `SnapshotServiceApi` |
| `production` | Lots de production, distribution par canal | `ProductionAllocationApi`, `DistributionServiceApi`, `VenteBoutiqueApi` + DTO de reporting |
| `achats` | Achats fournisseurs, réceptions, retours, paiements | — |
| `ventes` | Ventes en boutique, retours, annulations | `LigneVenteBoutiqueStatisticsApi` |
| `abonnements` | Abonnements, consommations, paiements, versements, imports | `AbonnementApi`, `AbonnementStatisticsApi` |
| `livreurs` | Commissions, comptes rendus journaliers, versements | `LivreurStatisticsApi` |
| `comptabilite` | Caisses, mouvements, périodes, résultats, dépenses | `PeriodeLookupApi`, `AccountingPeriodApi`, `CaisseApi`, `FinanceOperations`, `FinanceStatistics` |
| `rh` | Employés, contrats, pointage, absences, avances, paie | — |
| `reporting` | Tableau de bord, KPI, exports | — |
| `notifications` | Notifications temps réel | — |

### 4.2 Graphe de dépendances réel

Le graphe est construit à partir des `import` du code source (hors dépendances vers `shared`, que tous les modules utilisent). Il est **sans cycle** : les modules se rangent en couches, chacun ne dépendant que des couches inférieures.

```mermaid
flowchart LR
    abonnements --> administration
    abonnements --> production
    achats --> administration
    achats --> stocks
    administration
    comptabilite --> abonnements
    comptabilite --> administration
    comptabilite --> livreurs
    comptabilite --> stocks
    comptabilite --> ventes
    livreurs --> abonnements
    livreurs --> administration
    livreurs --> production
    notifications
    production --> administration
    production --> stocks
    reporting --> abonnements
    reporting --> achats
    reporting --> administration
    reporting --> comptabilite
    reporting --> livreurs
    reporting --> production
    reporting --> stocks
    reporting --> ventes
    rh --> administration
    rh --> comptabilite
    rh --> production
    stocks --> administration
    ventes --> administration
    ventes --> production
    ventes --> stocks
```

| Couche | Modules |
| --- | --- |
| 0 | `administration`, `notifications` (+ noyau `shared`) |
| 1 | `stocks` |
| 2 | `achats`, `production` |
| 3 | `abonnements`, `ventes` |
| 4 | `livreurs` |
| 5 | `comptabilite` |
| 6 | `reporting`, `rh` |

Cette absence de cycle est **protégée par un test** (`ModuleDependencyCycleTest`) : toute nouvelle dépendance qui referme une boucle fait échouer le build. Elle a été obtenue en supprimant 111 imports inutiles qui créaient des dépendances fantômes (voir [ADR-015](architecture-decisions/ADR-index.md#adr-015--modules-sans-cycle-garantis-par-un-test)).

### 4.3 Règles de modularité

1. Chaque module déclare ses dépendances autorisées dans `package-info.java` avec `@ApplicationModule(allowedDependencies = {...})`.
2. Un module n'accède à un autre que par ses packages exposés (`api`, `dto`, `event`, parfois `model`/`service` selon la déclaration) ; les packages `internal` ne sont jamais utilisables de l'extérieur.
3. Les échanges asynchrones passent par des **événements** (section suivante) plutôt que par des appels directs, chaque fois que l'effet peut être différé ou découplé.
4. Les références entre modules se font **par identifiant** (sans clé étrangère SQL), voir le [modèle de données](data/data-model.md#5-références-entre-modules-sans-clé-étrangère).
5. `BoulangerieModularityTest` vérifie les dépendances déclarées, `ModuleDependencyCycleTest` interdit les cycles, et `BoulangerieDocumentationTest` génère les diagrammes PlantUML dans `target/spring-modulith-docs`.

---

## 5. Événements métier

### 5.1 Principe

Les modules publient des événements Spring (`ApplicationEventPublisher`). Deux phases transactionnelles sont utilisées :

| Phase | Usage | Garantie |
| --- | --- | --- |
| `BEFORE_COMMIT` | Écritures comptables (mouvements de caisse) | L'effet fait partie de la **même transaction** que l'opération métier : tout réussit ou tout est annulé |
| `AFTER_COMMIT` | Notifications temps réel, journal d'audit | L'effet n'a lieu que si la transaction est **validée** |

Les événements qui doivent être notifiés implémentent `Notifiable` (libellé, montant et, au besoin, un message de notification distinct) ; le type de notification est dérivé du nom de la classe. Les messages destinés aux utilisateurs privilégient les libellés métier, tandis que les libellés comptables conservent leur traçabilité.

### 5.2 Catalogue

| Événement | Publié par | Consommé par | Phase |
| --- | --- | --- | --- |
| `MouvementCaisseEvent` | `ventes` (paiement, remboursement, complément) | `comptabilite` → crée le mouvement de caisse ; `notifications` | `BEFORE_COMMIT` ; `AFTER_COMMIT` |
| `CompteRenduLivreurClotureEvent` | `livreurs` (clôture d'un compte rendu) | `comptabilite` → entrée de caisse « versement livreur » ; `notifications` | `BEFORE_COMMIT` ; `AFTER_COMMIT` |
| `VersementAbonnementEnregistreEvent` | `abonnements` (versement global) | `comptabilite` → entrée de caisse ; `notifications` | `BEFORE_COMMIT` ; `AFTER_COMMIT` |
| `PaiementAbonnementEnregistreEvent` | `abonnements` | `notifications` | `AFTER_COMMIT` |
| `VentePayeeEvent`, `VenteAnnuleeEvent`, `VenteRetourneeEvent` | `ventes` | `notifications` | `AFTER_COMMIT` |
| `AchatReceptionneEvent` | `achats` | `notifications` | `AFTER_COMMIT` |
| `DepenseEnregistreeEvent` | `comptabilite` | `notifications` | `AFTER_COMMIT` |
| `PeriodeAutomatiqueEvent` | `comptabilite` (tâche planifiée) | `notifications` | `AFTER_COMMIT` |
| `StockSeuilAtteintEvent` | `stocks` (alerte de seuil) | `notifications` | `AFTER_COMMIT` |
| `UtilisateurCreeEvent` | `administration` | `notifications` | `AFTER_COMMIT` |
| `AuditEvent` | `shared` (écouteur JPA `@PostPersist` / `@PostUpdate` / `@PostRemove`) | `shared` → enregistre une ligne `audit_logs` | `AFTER_COMMIT` |

### 5.3 Pourquoi des événements ici

- `ventes`, `livreurs` et `abonnements` **n'appellent pas** `comptabilite` pour écrire en caisse : ils publient un fait, `comptabilite` réagit. Cela réduit le couplage (même s'il subsiste des dépendances, voir le [constat](#9-constats-et-dette-technique)).
- Le choix de `BEFORE_COMMIT` pour la caisse garantit qu'il n'existe **jamais** de vente payée sans mouvement de caisse, ni l'inverse.

---

## 6. Structure interne d'un module et patrons de conception

```mermaid
flowchart TB
    CT["controller<br/>@RestController, @PreAuthorize"] --> SV["service<br/>(interfaces)"]
    SV --> IM["service.impl<br/>(logique applicative)"]
    IM --> RP["repository<br/>Spring Data JPA"]
    IM --> FA["factory<br/>création d'agrégats valides"]
    IM --> MP["mapper<br/>MapStruct"]
    RP --> MD["model<br/>entités riches + énumérations"]
    FA --> MD
    CT --- DT["dto<br/>records de requête / réponse"]
    MP --- DT
    IM -->|"publie"| EV["event"]
    API["api<br/>contrats vers les autres modules"] --> IM
```

| Patron | Où | Intention |
| --- | --- | --- |
| **Modèle de domaine riche** | `model/` (`Periode`, `Caisse`, `VenteBoutique`, `LotProduction`, `BulletinPaie`…) | Les règles d'état et les invariants vivent dans l'entité (`cloturer()`, `annuler()`, `verifierRetourPossible()`) et non dans des services anémiques |
| **Factory** | `*Factory` | Construire des agrégats toujours valides (`VenteFactory`, `AchatFactory`, `ProductionFactory`…) |
| **Mapper (MapStruct)** | `mapper/` | Séparer entités et DTO sans code de conversion manuel |
| **Specification** | `specification/`, `shared/specification` | Recherche multicritère composable (`search`) |
| **CRUD générique** | `GenericCrudController`, `DefaultService` | Huit référentiels héritent de 7 opérations standard (création, lecture, mise à jour, patch, suppression, archivage, restauration) |
| **Façade d'API de module** | `api/` (`*Api`, `*LookupApi`) | Contrat explicite et minimal entre modules |
| **Événement de domaine** | `event/` | Découpler les effets de bord (caisse, notification, audit) |
| **Calculateurs purs** | `ResultatCalculator`, `CommissionCalculator`, `CmpCalculator`, `WorkHoursCalculator` | Logique de calcul sans I/O, testable unitairement |
| **Objets de valeur immuables** | `record` pour les événements, `LaborRules`, la plupart des DTO (certains DTO de reporting sont des classes Lombok) | Objets sans état modifiable |

---

## 7. Mécanismes transverses

### 7.1 Sécurité

| Élément | Réalisation |
| --- | --- |
| Authentification | Keycloak OIDC ; l'API est un *resource server* **sans état** qui valide les JWT par `KEYCLOAK_ISSUER_URI` |
| Autorisation | `@EnableMethodSecurity` ; `@PreAuthorize("hasAnyRole(...)")` sur 217 des 224 endpoints ; rôles issus du claim `realm_access.roles` (`KeycloakJwtAuthenticationConverter`) |
| Routes publiques | `login`, `refresh`, `logout`, `/api/v1/public/**`, santé (`/actuator/health`, statut seul), Swagger (désactivé avec le profil `prod`), `/ws/**` |
| Comptes | Création **réservée aux administrateurs** ; pas d'inscription publique |
| CORS | Liste blanche `boulangerie.cors.allowed-origins` (env `CORS_ALLOWED_ORIGINS`) ; vide = aucun accès inter-origines |
| Réponses d'erreur | `RestAuthenticationEntryPoint` (401) et `RestAccessDeniedHandler` (403) renvoient du JSON |
| Anti force brute | `LoginRateLimiter` : 5 essais par email, 20 par IP, fenêtre de 15 minutes (en mémoire) |
| WebSocket | `StompAuthChannelInterceptor` exige un JWT à la connexion ; `NotificationSubscriptionInterceptor` contrôle abonnements et publications |
| Notifications | Audience par rôle, lecture par utilisateur, topics par rôle |
| Secrets | Variables d'environnement uniquement |
| Conteneur | Exécution sans privilèges (utilisateur dédié) |

### 7.2 Audit et traçabilité

- `AbstractAuditingEntity` : date et auteur de création / modification sur chaque entité.
- `AuditLogEntityListener` : à chaque création, modification ou suppression, publie un `AuditEvent` contenant un instantané des **champs scalaires** (pas de relations, pour éviter les chargements paresseux et les boucles de sérialisation). L'audit est enveloppé pour **ne jamais faire échouer** l'opération métier.
- `AuditLogEventListener` (`AFTER_COMMIT`) écrit l'`AuditLog`. Consultation par `GET /api/v1/audit` (rôle `ADMIN`).

### 7.3 Gestion des erreurs

`GlobalExceptionHandler` traduit les exceptions en réponses JSON `{ message, status }` : 400 (règle métier, validation), 401, 403, 404, 405, 409 (verrouillage optimiste, contrainte d'intégrité, conflit métier), 429 (limitation de connexion) et 500.

### 7.4 Concurrence et intégrité

- Verrouillage optimiste (`@Version`) sur `Caisse`, `Periode`, `StockProduit`, `StockIngredient` : évite la survente et la double clôture.
- Contraintes d'unicité en base pour les invariants d'idempotence (un lot par produit et par jour, une présence par employé et par jour, un bulletin par employé et par période…).
- Arithmétique `BigDecimal` : échelle 2 pour l'argent, 3 pour les quantités, arrondi `HALF_UP`.

### 7.5 Temps réel

WebSocket STOMP sur `/ws` (avec SockJS), préfixe applicatif `/app`.

- **Un topic par rôle** : `/topic/notifications/ADMIN`, `/MANAGER`, `/CAISSIER`, `/GESTIONNAIRE_PRODUCTION`. Le diffuseur publie chaque notification sur les topics de son audience.
- **Contrôle des abonnements** (`NotificationSubscriptionInterceptor`) : on ne peut s'abonner qu'aux topics des rôles que l'on possède ; l'ancien topic commun n'existe plus ; un client ne peut pas publier sur `/topic/**` (sinon le courtier simple relaierait ses messages aux autres).
- Les notifications sont conservées **en mémoire** (500 au maximum), avec un état « lu » par utilisateur.

### 7.6 Tâches planifiées

`PeriodeSchedulingService` : le 1ᵉʳ de chaque mois à 00 h 05 (`Africa/Dakar`), clôture de la période ouverte puis ouverture de la période du mois ; chaque issue publie un `PeriodeAutomatiqueEvent`. Configurable par `boulangerie.periode.cron` et `boulangerie.periode.timezone`.

### 7.7 Journalisation

`LoggingAspect` (AOP) trace les appels des composants du projet au niveau `DEBUG`. Les opérations sensibles (finalisation de production, clôture de compte rendu) journalisent un message métier au niveau `INFO` avec l'utilisateur courant.

---

## 8. Tactiques par attribut de qualité

| Attribut | Tactiques en place |
| --- | --- |
| **Intégrité des données** | Transactions, écriture de caisse `BEFORE_COMMIT`, unicités en base, verrouillage optimiste, `ddl-auto=validate` |
| **Sécurité** | JWT stateless, RBAC par méthode, création de compte réservée aux administrateurs, limitation du login, notifications par rôle, CORS configurable, conteneur non privilégié, secrets hors code, audit |
| **Performance** | 82 index (statuts, dates, clés étrangères, composites), pagination systématique, requêtes par spécifications, recherche légère `autocomplete` |
| **Maintenabilité** | Modules sans cycle (test automatique), modèle de domaine riche, calculateurs purs, MapStruct, migrations versionnées, intégration continue |
| **Évolutivité fonctionnelle** | Règles de paie regroupées dans un objet `LaborRules` ; ajout d'un canal ou d'un type de mouvement par simple extension d'énumération |
| **Portabilité** | Conteneur Docker, configuration 12-factor, `PORT` configurable |
| **Observabilité** | Endpoint de santé public (statut seul), journal d'audit, logs applicatifs |
| **Testabilité** | Test d'architecture, test de démarrage avec Testcontainers, tests unitaires des calculs de paie |

---

## 9. Constats et dette technique

Cette section est volontairement factuelle. Elle distingue ce qui a été corrigé de ce qui reste à faire.

### 9.1 Dette corrigée

| # | Constat initial | Correction |
| --- | --- | --- |
| 1 | **Cycles entre modules** : `production`, `abonnements`, `ventes`, `livreurs`, `comptabilite` et `reporting` s'importaient mutuellement ; `BoulangerieModularityTest` passait malgré tout | 111 imports inutiles supprimés (74 fichiers) : plus aucun cycle ; `ModuleDependencyCycleTest` empêche le retour en arrière ([ADR-015](architecture-decisions/ADR-index.md#adr-015--modules-sans-cycle-garantis-par-un-test)) |
| 2 | **Création de comptes ouverte à tous**, rôle choisi par l'appelant | Réservée aux administrateurs ([ADR-013](architecture-decisions/ADR-index.md#adr-013--création-de-comptes-réservée-aux-administrateurs)) |
| 3 | **Notifications globales** visibles de tous (montants compris) et effaçables par tout utilisateur | Audience par rôle, lecture par utilisateur, topics WebSocket par rôle, abonnement contrôlé, publication client interdite, suppression réservée à `ADMIN` / `MANAGER` ([ADR-012](architecture-decisions/ADR-index.md#adr-012--notifications-ciblées-par-rôle)) |
| 4 | **Mode de paiement perdu** : le mouvement de caisse d'une vente était toujours `CASH` | Le mode réel est conservé (les remboursements le faisaient déjà) |
| 5 | **CORS non défini**, origines WebSocket ouvertes, Swagger toujours actif | `CORS_ALLOWED_ORIGINS` (REST et WebSocket) et profil `prod` ([ADR-014](architecture-decisions/ADR-index.md#adr-014--cors-configurable-profil-prod-et-santé-publique)) |
| 6 | **Pas de CI/CD** | Workflow GitHub Actions : build, tests, image Docker ([ADR-016](architecture-decisions/ADR-index.md#adr-016--conteneur-non-privilégié-et-intégration-continue)) |
| 7 | **Image Docker en root**, sans réglage mémoire | Utilisateur dédié, `-XX:MaxRAMPercentage=75` |
| 8 | **Compose** : base `keycloak` à créer à la main, healthcheck en 401 | Script d'initialisation PostgreSQL ; `/actuator/health` public (statut seul) |
| 9 | **Code mort** : constante de rétention des instantanés non utilisée | Supprimée |
| 10 | **État en mémoire** : notifications (500 max), limiteur de connexion, courtier WebSocket simple | Notifications et tentatives de connexion externées via Redis ; courtier STOMP relay configurable vers RabbitMQ ; repli mémoire automatique |
| 11 | **Couverture de tests faible** sur les modules financiers | 19 tests unitaires ciblent caisse, périodes, ventes et achats, avec validation des règles de solde, retour, paiement et réception |

### 9.2 Dette restante

| # | Constat | Impact | Piste |
| --- | --- | --- | --- |
| 1 | **Couplage fort sans cycle** : `comptabilite` et `reporting` utilisent directement des modèles et repositories d'autres modules (par exemple `VersementsReportingServiceImpl`, `KpiCalculator`) | Un changement interne d'un module peut casser ces consommateurs | Passer par des interfaces `api` ; déplacer les rapports de versements vers `reporting` |
| 3 | **Solde théorique de caisse** : somme de tous les modes de paiement | Un paiement par mobile money ou carte gonfle le solde attendu en espèces et crée un écart à la fermeture | Décision métier : ne compter que les espèces, ou suivre les autres modes à part |
| 4 | **Observabilité minimale** : pas de métriques | Pas de supervision de la charge ni des erreurs | Micrometer / Prometheus sur un port de gestion |
| 5 | **Références entre modules sans clé étrangère** | La base ne protège pas contre les identifiants orphelins | Vérifications dans les services, contrôles périodiques |
| 6 | **Messages d'erreur en français uniquement** | Pas d'internationalisation | Externaliser les messages (`MessageSource`) |
| 7 | **Règles de paie dans le code**, jours fériés sans API | Modifier une règle ou un jour férié demande un déploiement ou du SQL | Règles versionnées en base, API des jours fériés |
| 9 | **Sauvegardes manuelles**, pas de haute disponibilité | Reprise après incident lente | Automatiser, répliquer |
| 10 | **Fichiers locaux inutiles** (`migration/`, `migration_old/`, sauvegardes `.sql`) | Risque de publier des données | Les retirer du dépôt local (ils sont désormais ignorés par Git) |
