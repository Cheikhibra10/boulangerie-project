# 🥖 Boulangerie Project

**Plateforme de gestion de boulangerie** : production, ventes en boutique, stocks, achats, abonnements clients, livreurs, comptabilité, ressources humaines (pointage, absences, paie) et reporting.

Backend REST modulaire (monolithe modulaire Spring Modulith), sécurisé par Keycloak, conçu pour le contexte sénégalais : fuseau `Africa/Dakar`, droit du travail sénégalais pour la paie, messages en français.

| | |
| --- | --- |
| **Version** | 1.0.0 |
| **Langage / framework** | Java 21 · Spring Boot 3.4.0 · Spring Modulith 1.4.4 |
| **Données** | PostgreSQL 15+ · Flyway (11 migrations, 48 tables) |
| **Identité** | Keycloak 26 (OIDC, JWT, rôles de realm) |
| **API** | 224 endpoints REST + WebSocket STOMP · Swagger UI |
| **Taille du code** | ≈ 38 000 lignes Java, 812 fichiers, 12 modules |
| **Conteneurs** | Dockerfile multi-étapes · Docker Compose |
| **Licence** | À définir |

## 📚 Documentation

| Document | Contenu |
| --- | --- |
| **Ce fichier** | Vue d'ensemble, exigences, démarrage, configuration, sécurité, règles de paie, limites connues |
| [`docs/README.md`](docs/README.md) | Index, sources de vérité et navigation de la documentation |
| [`docs/product/project-brief.md`](docs/product/project-brief.md) | Brief, acteurs, objectifs, périmètre, contraintes et succès |
| [`docs/product/requirements.md`](docs/product/requirements.md) | Exigences fonctionnelles et critères d'acceptation |
| [`docs/product/glossary.md`](docs/product/glossary.md) | Glossaire métier, flux, cycles de vie, règles et formules |
| [`docs/architecture/README.md`](docs/architecture/README.md) | Contexte, déploiement, modules, événements, tactiques et dette |
| [`docs/architecture/data/data-model.md`](docs/architecture/data/data-model.md) | Conventions, 48 tables, diagrammes entité-relation, contraintes, index et migrations |
| [`docs/architecture/integration/integration-contracts.md`](docs/architecture/integration/integration-contracts.md) | Catalogue des 224 endpoints REST et conventions d'intégration |
| [`docs/architecture/architecture-decisions/ADR-index.md`](docs/architecture/architecture-decisions/ADR-index.md) | Journal des décisions d'architecture |
| [`docs/architecture/operations/runbook.md`](docs/architecture/operations/runbook.md) | Déploiement, sauvegarde, migrations, supervision, incidents et opérations |
| [`CHANGELOG.md`](CHANGELOG.md) | Journal des modifications, changements incompatibles |

---

## Table des matières

1. [Présentation](#1-présentation)
2. [Acteurs, rôles et droits d'accès](#2-acteurs-rôles-et-droits-daccès)
3. [Exigences fonctionnelles](#3-exigences-fonctionnelles)
4. [Exigences non fonctionnelles](#4-exigences-non-fonctionnelles)
5. [Architecture](#5-architecture)
6. [Stack technique](#6-stack-technique)
7. [Prérequis](#7-prérequis)
8. [Démarrage rapide](#8-démarrage-rapide)
9. [Variables d'environnement](#9-variables-denvironnement)
10. [Docker et Docker Compose](#10-docker-et-docker-compose)
11. [Base de données et migrations](#11-base-de-données-et-migrations)
12. [Sécurité](#12-sécurité)
13. [Documentation de l'API](#13-documentation-de-lapi)
14. [Module RH — règles de paie (Sénégal)](#14-module-rh--règles-de-paie-sénégal)
15. [Tâches planifiées, temps réel, imports et exports](#15-tâches-planifiées-temps-réel-imports-et-exports)
16. [Tests et qualité](#16-tests-et-qualité)
17. [Structure du projet](#17-structure-du-projet)
18. [Dépannage](#18-dépannage)
19. [Limites connues et feuille de route](#19-limites-connues-et-feuille-de-route)
20. [Contribuer](#20-contribuer)
21. [Licence](#21-licence)

---

## 1. Présentation

### 1.1 Contexte et problème

Une boulangerie artisanale vend par plusieurs canaux en parallèle : la **boutique**, des **livreurs** qui revendent le pain et reversent l'argent chaque jour, des **abonnements** de clients livrés régulièrement, sans oublier les rations du personnel et les dons. Sans outil unique, il est difficile de savoir ce qui a été produit, vendu, encaissé ou perdu, de contrôler la caisse, de calculer le bénéfice du mois et de payer correctement les employés.

### 1.2 Objectifs

| # | Objectif | Moyen |
| --- | --- | --- |
| O1 | Centraliser l'activité (production → vente → caisse → résultat) | Un système unique avec des modules couplés par événements |
| O2 | Fiabiliser l'argent et le stock | Écritures de caisse atomiques, verrouillage optimiste, arithmétique décimale |
| O3 | Tracer toute modification sensible | Audit automatique, auteur et date sur toutes les entités |
| O4 | Piloter l'activité | Tableau de bord, KPI, alertes de stock, exports Excel / CSV |
| O5 | Payer les employés selon la loi | Moteur de paie sénégalais (heures supplémentaires, nuit, jours fériés, absences, avances) |

### 1.3 Périmètre

| Inclus | Hors périmètre actuel |
| --- | --- |
| Production, stocks, achats, ventes boutique, abonnements, livreurs | Application cliente (frontend) : seul le backend est dans ce dépôt |
| Caisses, dépenses, périodes comptables et résultat mensuel | Comptabilité générale légale (plan comptable, TVA, déclarations) |
| RH : employés, contrats, pointage, absences, avances, paie | Intégration à un prestataire de paiement (mobile money, carte) |
| Reporting, notifications temps réel, audit | Interface d'administration des jours fériés (voir section 14) |

---

## 2. Acteurs, rôles et droits d'accès

| Acteur | Rôle Keycloak | Responsabilités |
| --- | --- | --- |
| Administrateur | `ADMIN` | Accès complet, audit, comptes utilisateurs |
| Manager | `MANAGER` | Référentiels, achats, abonnements, livreurs, comptabilité, RH, reporting |
| Caissier | `CAISSIER` | Ventes en boutique, caisse, pointage |
| Gestionnaire de production | `GESTIONNAIRE_PRODUCTION` | Production, stocks, consultation des référentiels de fabrication |

Nombre d'endpoints accessibles par rôle et par module (l'API compte 224 endpoints, voir [`docs/architecture/integration/integration-contracts.md`](docs/architecture/integration/integration-contracts.md)) :

| Module | Endpoints | `ADMIN` | `MANAGER` | `CAISSIER` | `GESTIONNAIRE_PRODUCTION` | Sans contrôle de rôle |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Administration | 93 | 90 | 89 | 3 | 10 | 3 (connexion, renouvellement, déconnexion) |
| Production | 13 | 13 | 13 | — | 11 | — |
| Stocks | 9 | 9 | 9 | 3 | 5 | — |
| Ventes | 8 | 8 | 8 | 8 | — | — |
| Achats | 12 | 12 | 12 | — | — | — |
| Abonnements | 11 | 11 | 11 | — | — | — |
| Livreurs | 7 | 7 | 7 | — | — | — |
| Comptabilité | 25 | 25 | 25 | 7 | — | — |
| RH | 34 | 34 | 34 | 2 | — | — |
| Reporting | 5 | 5 | 5 | — | — | — |
| Notifications | 5 | 1 | 1 | — | — | 4 (utilisateur authentifié, filtrées selon son rôle) |
| Audit | 2 | 2 | — | — | — | — |

Les rôles exacts de chaque route sont déclarés par `@PreAuthorize` et visibles dans Swagger.

---

## 3. Exigences fonctionnelles

Chaque exigence correspond à une capacité **présente dans le code**. Le détail des règles associées se trouve dans [`docs/product/glossary.md`](docs/product/glossary.md).

### 3.1 Administration et référentiels

| ID | Exigence |
| --- | --- |
| FR-ADM-01 | Gérer le catalogue de produits : libellé, type, prix de détail, de gros et livreur, catégorie, image, archivage |
| FR-ADM-02 | Gérer les ingrédients avec leur unité d'achat |
| FR-ADM-03 | Gérer des recettes versionnées ; la farine y est mesurée en sacs |
| FR-ADM-04 | Gérer fournisseurs, livreurs, clients, catégories de produits et de dépenses |
| FR-ADM-05 | Gérer les utilisateurs et leurs rôles (comptes créés dans Keycloak) |
| FR-ADM-06 | S'authentifier : connexion, renouvellement et révocation du jeton |
| FR-ADM-07 | Archiver et restaurer un référentiel plutôt que le supprimer |

### 3.2 Production et stocks

| ID | Exigence |
| --- | --- |
| FR-PRO-01 | Planifier un lot de production (produit, recette, sacs de farine, quantité prévue), un seul par produit et par jour |
| FR-PRO-02 | Finaliser un lot : consommer les ingrédients de la recette, mettre le produit fini en stock |
| FR-PRO-03 | Répartir la production entre canaux (livreur, boutique, abonnement, ration personnelle, aumône, vente fast-food) avec l'état du pain |
| FR-PRO-04 | Consulter, rechercher et exporter (Excel / CSV mensuel) les lots et leurs destinations |
| FR-STO-01 | Consulter le stock d'un ingrédient (avec historique paginé) ou d'un produit fini ; vérifier qu'il suffit |
| FR-STO-02 | Enregistrer des mouvements : réception d'achat, consommation de production, perte, retour fournisseur, ajustement |
| FR-STO-03 | Définir un seuil d'alerte par ingrédient et être notifié quand il est atteint |
| FR-STO-04 | Enregistrer le stock initial d'une période et consulter les instantanés de clôture |
| FR-STO-05 | Valoriser les ingrédients au coût moyen pondéré |

### 3.3 Achats, ventes, abonnements et livreurs

| ID | Exigence |
| --- | --- |
| FR-ACH-01 | Créer un achat fournisseur, ajouter et modifier ses lignes |
| FR-ACH-02 | Réceptionner un achat (totalement ou partiellement) et alimenter le stock |
| FR-ACH-03 | Retourner des ingrédients au fournisseur, avec motif |
| FR-ACH-04 | Enregistrer les paiements fournisseurs (partiels possibles) et suivre les statuts de réception et de paiement |
| FR-ACH-05 | Annuler un achat ; rechercher les achats |
| FR-VEN-01 | Créer une vente en boutique avec son paiement exact ; le stock boutique est vérifié |
| FR-VEN-02 | Enregistrer l'inventaire des restants en fin de journée |
| FR-VEN-03 | Gérer les retours (dans les 10 minutes) et les annulations avec remboursement |
| FR-VEN-04 | Consulter et rechercher les ventes |
| FR-ABO-01 | Créer un abonnement et y ajouter des clients avec leur prix unitaire |
| FR-ABO-02 | Saisir la consommation journalière d'un client ou l'importer par fichier CSV / Excel |
| FR-ABO-03 | Enregistrer les paiements des clients et les versements globaux d'un abonnement |
| FR-ABO-04 | Exporter les consommations mensuelles (Excel, CSV) |
| FR-LIV-01 | Définir les commissions par livreur et par produit, avec période de validité |
| FR-LIV-02 | Établir le compte rendu journalier d'un livreur : livré, abonnement, retours, offert, dépenses |
| FR-LIV-03 | Clôturer le compte rendu avec le versement ; calculer le reliquat et mettre à jour le solde du livreur |
| FR-LIV-04 | Consulter l'historique des comptes rendus d'un livreur |

### 3.4 Comptabilité et reporting

| ID | Exigence |
| --- | --- |
| FR-COM-01 | Ouvrir une caisse (une par jour) et la fermer avec le solde physique ; motif obligatoire en cas d'écart |
| FR-COM-02 | Tenir le journal des mouvements de caisse, alimenté automatiquement par les ventes, remboursements, versements et paiements |
| FR-COM-03 | Enregistrer les dépenses par catégorie |
| FR-COM-04 | Gérer les périodes mensuelles : créer, fermer, rouvrir, clôturer |
| FR-COM-05 | Calculer le résultat de la période, répartir le bénéfice entre gérant (30 %) et boulangerie (70 %) et reporter la part de la boulangerie |
| FR-COM-06 | Produire des rapports de versements (Excel / CSV) et des statistiques comptables |
| FR-REP-01 | Afficher un tableau de bord : chiffre d'affaires par canal, quantité produite et vendue, taux d'écoulement, alertes de stock, reliquat des livreurs, crédits clients, abonnements actifs, solde théorique de caisse |
| FR-REP-02 | Afficher les meilleurs produits, l'évolution des ventes et l'état des achats |

### 3.5 Ressources humaines et transverse

| ID | Exigence |
| --- | --- |
| FR-RH-01 | Gérer employés et contrats (type, équipe, jour de repos, salaire de base) |
| FR-RH-02 | Pointer l'arrivée et le départ, y compris pour un service de nuit |
| FR-RH-03 | Gérer les absences selon un circuit d'approbation |
| FR-RH-04 | Gérer les avances sur salaire et leur déduction du bulletin |
| FR-RH-05 | Générer, valider et marquer comme payé un bulletin de paie (heures supplémentaires, majorations, retenues) |
| FR-RH-06 | Produire des rapports RH (masse salariale, absences) |
| FR-NOT-01 | Recevoir en temps réel les notifications des événements métier ; lister, marquer comme lues, supprimer |
| FR-AUD-01 | Consulter le journal d'audit (administrateur) |

---

## 4. Exigences non fonctionnelles

Légende : ✅ satisfait · 🟡 partiel · 🔴 à faire. La colonne « Mise en œuvre » dit **ce que le code fait aujourd'hui**.

### 4.1 Sécurité

| ID | Exigence | Mise en œuvre | Statut |
| --- | --- | --- | :---: |
| NFR-SEC-01 | Authentification centralisée, aucun mot de passe en base applicative | Keycloak (OIDC) ; l'API valide des JWT sans état | ✅ |
| NFR-SEC-02 | Autorisation par rôle sur chaque route | `@PreAuthorize` sur 217 des 224 routes ; les 7 autres sont `login`, `refresh`, `logout` (publiques) et 4 routes de notifications (utilisateur authentifié, filtrées par rôle). La création de compte est réservée aux administrateurs | ✅ |
| NFR-SEC-03 | Protection contre la force brute | 5 essais par email et 20 par IP sur 15 minutes, **en mémoire, par instance** | 🟡 |
| NFR-SEC-04 | Secrets hors du code | Variables d'environnement ; `.env` ignoré par Git | ✅ |
| NFR-SEC-05 | Chiffrement en transit | TLS à terminer en amont de l'application ; CORS et WebSocket restreignables par `CORS_ALLOWED_ORIGINS` | 🟡 |
| NFR-SEC-06 | Traçabilité des modifications | Audit JPA automatique + journal d'audit consultable | ✅ |
| NFR-SEC-07 | Protection des données personnelles (employés, salaires) | Accès par rôle ; chiffrement au repos et politique de rétention à définir | 🟡 |

### 4.2 Intégrité et fiabilité

| ID | Exigence | Mise en œuvre | Statut |
| --- | --- | --- | :---: |
| NFR-INT-01 | Cohérence entre opération métier et caisse | Écriture de caisse en `BEFORE_COMMIT`, même transaction | ✅ |
| NFR-INT-02 | Pas de perte d'écriture concurrente sur les données critiques | Verrouillage optimiste sur caisses, périodes, stocks (HTTP 409) | ✅ |
| NFR-INT-03 | Exactitude des montants | `BigDecimal`, échelle 2, arrondi `HALF_UP` ; quantités à l'échelle 3 | ✅ |
| NFR-INT-04 | Intégrité référentielle | Clés étrangères dans chaque module ; références entre modules par identifiant, sans contrainte SQL | 🟡 |
| NFR-INT-05 | Schéma reproductible | Flyway, `ddl-auto=validate`, migrations immuables | ✅ |

### 4.3 Performance et scalabilité

| ID | Exigence | Mise en œuvre | Statut |
| --- | --- | --- | :---: |
| NFR-PERF-01 | Listes bornées | Pagination partout, recherche par spécifications, auto-complétion légère | ✅ |
| NFR-PERF-02 | Requêtes indexées | 82 index (clés étrangères, statuts, dates, composites) | ✅ |
| NFR-PERF-03 | Temps de réponse mesurés | Cible proposée : p95 < 500 ms en lecture pour 50 utilisateurs simultanés ; **aucun test de charge** | 🔴 |
| NFR-SCAL-01 | Montée en charge verticale | API sans état de session | ✅ |
| NFR-SCAL-02 | Montée en charge horizontale | Bloquée par l'état en mémoire (notifications, limiteur de connexion, courtier WebSocket) | 🔴 |

### 4.4 Disponibilité, exploitation et observabilité

| ID | Exigence | Mise en œuvre | Statut |
| --- | --- | --- | :---: |
| NFR-AVAIL-01 | Sauvegarde et restauration | Procédure `pg_dump` / `pg_restore` documentée ; **pas d'automatisation ni de haute disponibilité** | 🟡 |
| NFR-OBS-01 | Santé applicative | `/actuator/health` | ✅ |
| NFR-OBS-02 | Journalisation | Aspect de logs (`DEBUG`), logs métier (`INFO`) sur les opérations sensibles | 🟡 |
| NFR-OBS-03 | Métriques et alertes | Non exposées | 🔴 |
| NFR-PORT-01 | Portabilité | Dockerfile, configuration par variables d'environnement, port configurable | ✅ |

### 4.5 Maintenabilité et qualité

| ID | Exigence | Mise en œuvre | Statut |
| --- | --- | --- | :---: |
| NFR-MAINT-01 | Frontières de modules contrôlées | `@ApplicationModule` + `BoulangerieModularityTest` + `ModuleDependencyCycleTest` : **aucune dépendance cyclique** entre modules | ✅ |
| NFR-MAINT-02 | Tests automatisés | 10 classes de test (architecture, démarrage, paie, notifications) ; modules financiers à couvrir | 🟡 |
| NFR-MAINT-03 | Intégration continue | GitHub Actions : build, tests (Testcontainers), vérification de modularité, construction de l'image Docker | ✅ |
| NFR-MAINT-04 | Documentation | README, `docs/`, Swagger | ✅ |

### 4.6 Localisation et conformité

| ID | Exigence | Mise en œuvre | Statut |
| --- | --- | --- | :---: |
| NFR-I18N-01 | Fuseau, format de date, devise locaux | `Africa/Dakar`, `dd/MM/yyyy HH:mm:ss`, montants sans devise explicite (franc CFA implicite) | ✅ |
| NFR-I18N-02 | Interface bilingue | Messages d'erreur uniquement en français | 🔴 |
| NFR-COMP-01 | Paie conforme au droit du travail sénégalais | Règles paramétrables dans `LaborRules` ; validation juridique à confirmer avec un conseil | 🟡 |

---

## 5. Architecture

Résumé ; le détail est dans [`docs/architecture/README.md`](docs/architecture/README.md).

```mermaid
flowchart TB
    U["Utilisateurs<br/>Admin · Manager · Caissier · Gestionnaire"] --> F["Application cliente / Swagger UI"]
    F -->|"REST + JWT"| API
    F -->|"STOMP /ws"| API
    subgraph API["API Boulangerie — Spring Boot (monolithe modulaire)"]
        direction LR
        ADM[administration]
        PRO[production]
        STO[stocks]
        ACH[achats]
        VEN[ventes]
        ABO[abonnements]
        LIV[livreurs]
        COM[comptabilite]
        RH[rh]
        REP[reporting]
        NOT[notifications]
        SHA[shared]
    end
    API -->|"JDBC"| DB[(PostgreSQL)]
    API -->|"JWT · admin"| KC[Keycloak]
    API -->|"images"| CL[Cloudinary]
```

### Principes

- **Monolithe modulaire** : un module par package sous `com.boulangerie`, dépendances autorisées déclarées dans `package-info.java` et vérifiées par un test.
- **Couches par module** : `controller` → `service` (interface) / `service.impl` → `repository` → `model` ; `dto`, `mapper` (MapStruct), `factory`, `specification`, `api` (contrat vers les autres modules).
- **Modèle de domaine riche** : les règles d'état vivent dans les entités (`annuler()`, `cloturer()`, `verifierRetourPossible()`).
- **Événements transactionnels** : les écritures de caisse partent en `BEFORE_COMMIT` (atomiques avec l'opération), les notifications et l'audit en `AFTER_COMMIT`.
- **Sans état côté API** : l'identité vient du JWT Keycloak.

### Flux principal

```mermaid
flowchart LR
    A[Achat] -->|"réception"| B[(Stock ingrédients)]
    B -->|"finalisation"| C[Lot de production]
    C --> D[(Stock produits)]
    C -->|"canaux"| E{Boutique · Livreur · Abonnement}
    E --> F[Ventes · Comptes rendus · Consommations]
    F --> G[(Caisse)]
    G --> H[Clôture de période : résultat, parts, report]
```

---

## 6. Stack technique

| Domaine | Technologie |
| --- | --- |
| Langage | Java 21 |
| Framework | Spring Boot 3.4.0 (Web, Data JPA, Validation, Security, Actuator, AOP, WebSocket) |
| Modularité | Spring Modulith 1.4.4 |
| Base de données | PostgreSQL 15+ (16 dans Docker) |
| Migrations | Flyway |
| Identité | Keycloak 26 · Spring Security *resource server* · client d'administration Keycloak 26.0.5 · JJWT |
| Mapping | MapStruct, Lombok |
| Documentation | SpringDoc OpenAPI (Swagger UI) |
| Import / export | Apache POI (Excel), Commons CSV |
| Médias | Cloudinary |
| Tests | JUnit 5, Spring Boot Test, Spring Modulith Test, Testcontainers (PostgreSQL) |
| Conteneurs | Docker, Docker Compose |

---

## 7. Prérequis

| Outil | Version |
| --- | --- |
| JDK | 21 |
| Maven | 3.9+ (ou le wrapper `mvnw` / `mvnw.cmd`) |
| PostgreSQL | 15+ |
| Keycloak | 26, avec un realm configuré (section 8.3) |
| Docker | Pour Docker Compose et pour `SmokeTest` (Testcontainers) |
| Cloudinary | Compte pour les images (valeurs factices acceptées si inutilisé) |

---

## 8. Démarrage rapide

### 8.1 Cloner le dépôt

```bash
git clone <url-du-depot>
cd boulangerie-project
```

### 8.2 Démarrer PostgreSQL

```bash
docker run -d --name boulangerie-postgres \
  -e POSTGRES_DB=boulangerie -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=changeme \
  -p 5432:5432 postgres:16-alpine
```

La base `boulangerie` doit exister et être vide au premier lancement : Flyway crée le schéma.

### 8.3 Configurer Keycloak

1. Créer un **realm** (ex. `boulangerie-realm`).
2. Créer le client **`boulangerie-api`** : *Client authentication* **activé** (client confidentiel, secret dans `KEYCLOAK_CLIENT_SECRET`) et *Direct access grants* **activé** (la connexion de l'API échange email et mot de passe contre un jeton).
3. Créer les **rôles de realm** `ADMIN`, `MANAGER`, `CAISSIER`, `GESTIONNAIRE_PRODUCTION` (lus dans `realm_access.roles`).
4. Créer un premier utilisateur avec le rôle `ADMIN` dans la console Keycloak : il est synchronisé automatiquement dans l'application à sa première requête. **Aucune inscription publique n'existe** : les autres comptes sont créés par un administrateur (`POST /api/v1/auth/register`).
5. Le compte d'administration (`KEYCLOAK_ADMIN`, client `admin-cli` par défaut) permet à l'API de créer des utilisateurs et d'attribuer des rôles.

`KEYCLOAK_ISSUER_URI` est de la forme `http://localhost:9095/realms/boulangerie-realm`.

### 8.4 Variables d'environnement

```bash
cp .env.example .env     # puis renseigner les valeurs
```

> ⚠️ Spring Boot ne lit **pas** `.env` tout seul : chargez-le dans votre session ou dans la configuration de votre IDE.

```bash
# Linux / macOS
set -a && source .env && set +a
```

```powershell
# Windows PowerShell
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=\s]+)\s*=\s*(.*)$') { [Environment]::SetEnvironmentVariable($matches[1], $matches[2]) }
}
```

### 8.5 Compiler et lancer

```bash
# Développement (base locale, SQL affiché)
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Ou construire puis lancer le JAR
mvn clean package -DskipTests
java -jar target/boulangerie-project-1.0.0.jar
```

### 8.6 Vérifier

- Swagger UI : <http://localhost:8080/swagger-ui.html>
- Santé : <http://localhost:8080/actuator/health> (route protégée : fournir un jeton)

---

## 9. Variables d'environnement

| Variable | Obligatoire | Description |
| --- | :---: | --- |
| `SPRING_DATASOURCE_URL` | ✅ | URL JDBC, ex. `jdbc:postgresql://localhost:5432/boulangerie` |
| `SPRING_DATASOURCE_USERNAME` | ✅ | Utilisateur PostgreSQL |
| `SPRING_DATASOURCE_PASSWORD` | ✅ | Mot de passe PostgreSQL |
| `KEYCLOAK_ISSUER_URI` | ✅ | Émetteur des JWT |
| `KEYCLOAK_SERVER_URL` | ✅ | URL de base de Keycloak |
| `KEYCLOAK_REALM` | ✅ | Nom du realm |
| `KEYCLOAK_ADMIN` | ✅ | Compte administrateur Keycloak |
| `KEYCLOAK_ADMIN_PASSWORD` | ✅ | Mot de passe de ce compte |
| `KEYCLOAK_ADMIN_CLIENT_ID` | | Client d'administration (défaut `admin-cli`) |
| `KEYCLOAK_CLIENT_ID` | | Client de l'API (défaut `boulangerie-api`) |
| `KEYCLOAK_CLIENT_SECRET` | ✅ | Secret du client de l'API |
| `CLOUDINARY_CLOUD_NAME` · `CLOUDINARY_API_KEY` · `CLOUDINARY_API_SECRET` | ✅ | Identifiants Cloudinary, sans valeur par défaut : à définir (factices si les images ne sont pas utilisées) |
| `CLOUDINARY_FOLDER` | | Dossier de stockage (défaut `boulangerie`) |
| `PORT` | | Port HTTP (défaut `8080`) |
| `SPRING_PROFILES_ACTIVE` | | Profil Spring : `dev` (SQL affiché) ou `prod` (Swagger désactivé, pas de SQL dans les logs) |
| `CORS_ALLOWED_ORIGINS` | | Origines autorisées du frontend, séparées par des virgules (REST et WebSocket). Vide = aucun accès inter-origines côté REST |

**Docker Compose uniquement** : `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_DB`.

**Propriétés optionnelles**

| Propriété | Défaut | Rôle |
| --- | --- | --- |
| `boulangerie.periode.cron` | `0 5 0 1 * *` | Cycle mensuel des périodes comptables |
| `boulangerie.periode.timezone` | `Africa/Dakar` | Fuseau de ce cycle |

> 🔐 Ne versionnez **jamais** `.env`. Un modèle sans secret est fourni dans `.env.example`.

---

## 10. Docker et Docker Compose

### Image de l'application

Dockerfile multi-étapes : compilation Maven 3.9.9 / JDK 21, puis image d'exécution JRE 21 (port 8080) avec un **utilisateur non privilégié** et une JVM dimensionnée d'après la mémoire du conteneur (`-XX:MaxRAMPercentage=75`).

```bash
docker build -t boulangerie-api .
docker run -p 8080:8080 --env-file .env boulangerie-api
```

### Pile complète

| Service | Image | Port hôte |
| --- | --- | --- |
| `postgres` | `postgres:16-alpine` | `5432` |
| `keycloak` | `quay.io/keycloak/keycloak:26.0` (mode `start-dev`) | `9095` |
| `app` | construit depuis le `Dockerfile` | `8080` |

Avant le premier lancement :

1. Renseignez `POSTGRES_USER`, `POSTGRES_PASSWORD` et `POSTGRES_DB` dans `.env` (utilisées par Compose).
2. Lancez la pile : la base `keycloak` est créée automatiquement à la première initialisation du volume PostgreSQL (script `docker/postgres-init/01-keycloak-db.sql`).

```bash
docker compose up -d --build
```

> Si le volume PostgreSQL existe **déjà** (ancienne installation), le script ne s'exécute pas : créez la base une fois à la main avec `docker exec -it boulangerie-postgres psql -U <POSTGRES_USER> -d <POSTGRES_DB> -c "CREATE DATABASE keycloak;"`.

Le healthcheck de l'`app` appelle `/actuator/health`, route publique qui ne renvoie que le statut.

> ⚠️ `start-dev` est réservé au développement. En production : `start` derrière HTTPS. Voir [`docs/architecture/operations/runbook.md`](docs/architecture/operations/runbook.md).

---

## 11. Base de données et migrations

- Migrations dans `src/main/resources/db/migration`, exécutées au démarrage par Flyway.
- `spring.jpa.hibernate.ddl-auto=validate` : Hibernate ne modifie jamais le schéma.
- Nommage `V{numéro}__{description}.sql` ; la prochaine migration est **V12**.
- ⚠️ **Ne jamais modifier une migration déjà appliquée** (contrôle du checksum) : ajouter une nouvelle migration.

| Version | Contenu |
| --- | --- |
| V1 | Schéma initial : 40 tables |
| V2 | `etat_pain` sur `destinations_production` |
| V3 | `audit_logs` |
| V4 | Verrouillage optimiste (stocks, caisses, périodes) |
| V5 | 82 index de performance |
| V6 | Suppression de la conversion d'unité des ingrédients |
| V7 · V8 | Tables RH (employés, absences, contrats, bulletins, présences, avances) |
| V9 | Matricule facultatif (unicité partielle) |
| V10 | Équipe et jour de repos sur les contrats |
| V11 | Départ le lendemain, jours fériés, détail des heures et primes sur les bulletins |

Le modèle complet (48 tables, diagrammes entité-relation, contraintes, index) est dans [`docs/architecture/data/data-model.md`](docs/architecture/data/data-model.md). Les dossiers `migration/` et `migration_old/` à la racine sont des restes historiques non exécutés.

```bash
pg_dump -U <utilisateur> -h localhost -F c -f boulangerie.dump boulangerie
pg_restore -U <utilisateur> -h localhost -d boulangerie --clean boulangerie.dump
```

> 🔐 Ne versionnez jamais une sauvegarde de base : elle contient des données réelles.

---

## 12. Sécurité

### Authentification et autorisation

- Jeton obtenu auprès de Keycloak (ou par `POST /api/v1/auth/login`), envoyé dans `Authorization: Bearer <jeton>`.
- API **sans état** : validation des JWT par `KEYCLOAK_ISSUER_URI`. CSRF désactivé (normal pour une API à jetons).
- Rôles de realm → autorités `ROLE_<NOM>` → `@PreAuthorize` par méthode.
- Connexion limitée : 5 tentatives par email et 20 par IP sur 15 minutes (HTTP 429 au-delà).
- WebSocket : un jeton `Bearer` valide est exigé à la connexion STOMP.

### Routes sans jeton

`/api/v1/auth/login`, `/api/v1/auth/refresh`, `/api/v1/auth/logout`, `/api/v1/public/**`, `/actuator/health`, `/swagger-ui/**`, `/v1/api-docs/**` et `/ws/**` (la connexion STOMP exige ensuite un jeton). Toutes les autres routes demandent un jeton valide.

**Création de compte** : `POST /api/v1/auth/register` est réservée aux administrateurs ; il n'existe pas d'inscription publique.

### Notifications

- Chaque notification a une **audience** (rôles autorisés à la voir) définie dans `NotificationAudience` : ventes et mouvements de caisse pour `CAISSIER`, `MANAGER`, `ADMIN` ; alertes de stock pour `GESTIONNAIRE_PRODUCTION`, `MANAGER`, `ADMIN` ; tout le reste pour `MANAGER` et `ADMIN`.
- L'état « lu » est **par utilisateur** ; vider les notifications est réservé à `ADMIN` et `MANAGER`.
- WebSocket : un topic **par rôle** (`/topic/notifications/{ROLE}`) ; on ne peut s'abonner qu'aux topics de ses rôles, et un client ne peut pas publier sur `/topic/**`.

### Audit

Chaque création, modification ou suppression d'une entité auditée est tracée (auteur, date, instantané) et consultable par `ADMIN` sur `GET /api/v1/audit`.

### Recommandations de production

- Activer le profil `prod` (`SPRING_PROFILES_ACTIVE=prod`) : Swagger désactivé, pas de SQL dans les logs.
- Définir `CORS_ALLOWED_ORIGINS` avec les origines exactes du frontend (REST et WebSocket).
- HTTPS pour l'API et Keycloak ; Keycloak en mode `start`.
- Secrets dans le gestionnaire de secrets de la plateforme ; rotation régulière.
- Revue périodique des comptes et des rôles.

---

## 13. Documentation de l'API

- Swagger UI : <http://localhost:8080/swagger-ui.html> · OpenAPI JSON : <http://localhost:8080/v1/api-docs>
- Catalogue complet : [`docs/architecture/integration/integration-contracts.md`](docs/architecture/integration/integration-contracts.md) (224 endpoints, avec rôles).

Conventions :

- Listes **paginées** (`page`, `size`, `sort`) dans un objet `PageResponse` (`content`, `number`, `size`, `totalElements`, `totalPages`, `first`, `last`).
- Dates-heures au format `dd/MM/yyyy HH:mm:ss`, fuseau `Africa/Dakar`.
- Erreurs : `{ "message": "...", "status": <code> }` avec 400, 401, 403, 404, 405, 409, 429 ou 500.

Domaines principaux :

| Domaine | Base des routes |
| --- | --- |
| Référentiels et utilisateurs | `/api/v1/produits`, `/ingredients`, `/recettes`, `/fournisseurs`, `/livreurs`, `/clients`, `/utilisateurs`, `/categories-*` |
| Authentification | `/api/v1/auth` |
| Production | `/api/production` |
| Stocks | `/api/v1/stocks` |
| Ventes · Achats | `/api/ventes` · `/api/achats` |
| Abonnements | `/api/abonnements` |
| Livreurs | `/api/commissions`, `/api/comptes-rendus-livreurs` |
| Comptabilité | `/api/periodes`, `/api/v1/comptabilites`, `/api/v1/caisses`, `/api/depenses` |
| RH | `/api/v1/employes`, `/contrats`, `/presences`, `/absences`, `/avances-salaire`, `/bulletins-paie`, `/rh/reports` |
| Reporting | `/api/reporting`, `/api/v1/reporting` |
| Notifications · Audit | `/api/v1/notifications` · `/api/v1/audit` |

---

## 14. Module RH — règles de paie (Sénégal)

Le module `rh` génère des bulletins de paie à partir des contrats, du pointage, des absences et des avances.

### Contrats

Types : `CDI`, `CDD`, `STAGE`, `JOURNALIER`. Chaque contrat porte une **équipe** (`MATIN`, `SOIR`, `NUIT`) et, pour les journaliers, un **jour de repos hebdomadaire** (1 = lundi … 7 = dimanche). Un employé n'a qu'un contrat actif à la fois.

### Heures de travail

| Règle | Valeur |
| --- | --- |
| Semaine légale | 40 h (le salaire de base couvre 40 h par semaine) |
| De la 41ᵉ à la 48ᵉ heure | +15 % |
| À partir de la 49ᵉ heure | +40 % |
| Heures de nuit (22 h – 5 h) | +60 % |
| Dimanche de nuit et jours fériés | +100 % |
| Dimanche de jour | aucune majoration |
| Heures mensuelles de référence | 173,33 h |

- **Taux horaire** = salaire de base ÷ 173,33.
- Les **heures supplémentaires** sont payées **en entier** : taux horaire × (1 + majoration), car elles ne sont pas comprises dans le salaire de base.
- Les majorations de nuit, de dimanche de nuit et de jour férié sont des **suppléments** : ces heures sont déjà dans le salaire de base.
- **Pas de cumul** entre nuit, dimanche de nuit et jour férié : le taux le plus élevé s'applique. La majoration d'heures supplémentaires s'ajoute à la majoration horaire.
- La semaine suit le calendrier ISO (lundi → dimanche). Quand elle chevauche deux périodes, le calcul relit la **semaine entière** pour que les seuils de 40 h et 48 h soient justes.
- Un service de nuit est découpé par jour calendaire : les minutes après minuit comptent pour le jour suivant (dimanche, jour férié).
- Calcul en **minutes entières** ; un seul arrondi par ligne de montant.

### Pointage

- Une présence par employé et par jour ; seuls `PRESENT` et `RETARD` portent des heures payées.
- Service de nuit : l'indicateur `departLendemain` (positionné automatiquement pour un contrat d'équipe `NUIT`).
- **Anti-fraude** : en libre-service, l'arrivée et le départ sont ceux de l'**horloge du serveur**, pour le jour courant ; seuls `MANAGER` et `ADMIN` saisissent ou corrigent une heure.
- Un caissier ne peut pointer son départ que si le stock boutique du jour est épuisé.
- Les **anomalies** (arrivée ou départ manquant, durée nulle ou supérieure à 16 h, chevauchement) **bloquent** la génération du bulletin.
- Les **jours fériés** sont dans la table `jours_feries` (fêtes mobiles). Pas encore d'API : insertion en SQL.

```sql
INSERT INTO jours_feries (jour, libelle) VALUES ('2026-04-04', 'Fête de l''indépendance');
```

### Absences et retenues

| Absence | Effet sur la paie |
| --- | --- |
| Injustifiée (`ABSENCE_INJUSTIFIEE`) | Retenue |
| Refusée (`REFUSEE`), quel que soit son type | Retenue |
| Approuvée de type `CONGE`, `MALADIE` ou `PERMISSION` | Aucune retenue |
| En attente (`EN_ATTENTE`) | **Bloque** la génération du bulletin |
| Annulée (`ANNULEE`) | Ignorée |

Taux journalier de la retenue : contrat **journalier** → salaire de base ÷ nombre de jours du mois (le jour de repos n'est pas une absence) ; autres contrats → salaire de base ÷ 26 jours ouvrables.

### Avances et bulletin

- Les avances **approuvées** sont déduites du prochain bulletin ; elles redeviennent disponibles si ce bulletin est annulé ou supprimé.
- Statuts du bulletin : `BROUILLON` → `VALIDE` → `PAYE` (ou `ANNULE`). Un bulletin validé ou payé ne peut pas être supprimé ; un bulletin payé ne peut pas être annulé.
- Un bulletin par employé et par période. **Brut** = base + heures supplémentaires et majorations ; **net** = brut − retenues (absences, avances, retenues manuelles), jamais négatif.
- Le détail (minutes et montants par catégorie) est conservé sur le bulletin.

Décisions de conception : [ADR-010](docs/architecture/architecture-decisions/ADR-index.md#adr-010--moteur-de-paie-pur-en-minutes-entières) et [ADR-011](docs/architecture/architecture-decisions/ADR-index.md#adr-011--pointage-à-lhorloge-du-serveur).

---

## 15. Tâches planifiées, temps réel, imports et exports

### Tâche planifiée

**Cycle mensuel des périodes** : le 1ᵉʳ de chaque mois à 00 h 05 (`Africa/Dakar`), clôture de la période ouverte puis ouverture de celle du mois. Si la clôture échoue, la nouvelle période n'est pas ouverte automatiquement. Chaque issue produit une notification. Configurable par `boulangerie.periode.cron` et `boulangerie.periode.timezone`.

### Temps réel

- STOMP sur `/ws` (SockJS pris en charge), préfixe applicatif `/app`, jeton `Bearer` exigé à la connexion.
- Diffusion sur un topic **par rôle** : `/topic/notifications/ADMIN`, `/MANAGER`, `/CAISSIER`, `/GESTIONNAIRE_PRODUCTION` ; abonnement refusé si l'utilisateur n'a pas le rôle, publication client sur `/topic/**` interdite. Un client s'abonne aux topics de ses rôles.
- Notifications émises après validation de la transaction ; conservées **en mémoire** (500 au maximum), donc perdues au redémarrage.

### Imports et exports

- **Excel** : reporting, versements (comptabilité), production (Apache POI).
- **CSV** : consommations mensuelles des abonnements (import et export).

---

## 16. Tests et qualité

```bash
mvn test                                            # tous les tests
mvn test -Dtest=BoulangerieModularityTest           # architecture uniquement
mvn test -Dtest="WorkHoursCalculatorTest,AbsenceDeductionCalculatorTest,BulletinPaieTest"   # paie
```

| Test | Rôle |
| --- | --- |
| `BoulangerieModularityTest` | Vérifie les dépendances entre modules |
| `BoulangerieDocumentationTest` | Génère les diagrammes PlantUML dans `target/spring-modulith-docs` |
| `SmokeTest` | Démarre l'application avec PostgreSQL Testcontainers : **Docker requis** |
| `WorkHoursCalculatorTest` | Bandes 40 h / 48 h, nuit, dimanche, jour férié, semaines à cheval |
| `AbsenceDeductionCalculatorTest` | Jours d'absence et retenues |
| `BulletinPaieTest` | Brut, net et détail des primes |
| `ModuleDependencyCycleTest` | Échoue si une dépendance cyclique apparaît entre modules |
| `NotificationAudienceTest` · `NotificationSubscriptionInterceptorTest` | Audience par rôle, lecture par utilisateur, contrôle des abonnements WebSocket |

**État** : la couverture est faible en dehors de la paie et des notifications. Les priorités sont les modules financiers (caisse, périodes, ventes, achats). Voir la [feuille de route](#19-limites-connues-et-feuille-de-route).

---

## 17. Structure du projet

```text
boulangerie-project/
├── .github/workflows/ci.yml      # Intégration continue
├── docker/postgres-init/         # Création de la base Keycloak
├── docs/                         # Documentation détaillée
│   ├── architecture.md
│   ├── business-rules.md
│   ├── data-model.md
│   ├── api-reference.md
│   ├── decisions.md
│   └── operations.md
├── src/
│   ├── main/
│   │   ├── java/com/boulangerie/
│   │   │   ├── abonnements/      # Abonnements clients
│   │   │   ├── achats/           # Achats fournisseurs
│   │   │   ├── administration/   # Référentiels, utilisateurs, Keycloak, médias
│   │   │   ├── comptabilite/     # Caisses, périodes, dépenses, résultats
│   │   │   ├── livreurs/         # Commissions et comptes rendus
│   │   │   ├── notifications/    # Notifications temps réel
│   │   │   ├── production/       # Lots et distribution
│   │   │   ├── reporting/        # Tableau de bord, KPI, exports
│   │   │   ├── rh/               # Employés, pointage, absences, paie
│   │   │   │   ├── config/       #   Beans de paie
│   │   │   │   └── utils/        #   Calcul de paie pur (LaborRules, calculateurs)
│   │   │   ├── shared/           # Sécurité, audit, exceptions, WebSocket, pagination
│   │   │   ├── stocks/           # Stocks et mouvements
│   │   │   ├── ventes/           # Ventes en boutique
│   │   │   └── BoulangerieApplication.java
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── application-dev.properties
│   │       └── db/migration/     # V1 … V11
│   └── test/java/com/boulangerie/
├── Dockerfile
├── docker-compose.yml
├── .env.example
└── pom.xml
```

Chaque module suit la même organisation interne : `api`, `controller`, `dto`, `mapper`, `model`, `repository`, `service` / `service.impl`, `specification`, `factory`, `event`.

---

## 18. Dépannage

| Symptôme | Cause probable et solution |
| --- | --- |
| `Schema-validation: missing column` / `missing table` | Migration non appliquée (Hibernate en `validate`). Vérifier `flyway_schema_history`, relancer. |
| `Migration checksum mismatch` | Une migration appliquée a été modifiée. Rétablir son contenu et ajouter une nouvelle migration. |
| `401 Unauthorized` partout | Jeton expiré, ou `KEYCLOAK_ISSUER_URI` différent de l'émetteur (`iss`) du jeton. |
| `403 Forbidden` | Rôle de realm manquant pour cet utilisateur. |
| `409 Conflict` | Modification concurrente (caisse, période, stock) : recharger et relancer. |
| `429` à la connexion | Limitation de connexion : attendre 15 minutes. |
| Keycloak ne démarre pas avec Compose | Volume PostgreSQL créé avant le script d'initialisation : créer la base `keycloak` à la main (section 10). |
| Abonnement WebSocket refusé | On ne peut s'abonner qu'à `/topic/notifications/{ROLE}` avec un rôle que l'on possède (l'ancien topic commun n'existe plus). |
| Appel d'un autre domaine bloqué par le navigateur | Renseigner `CORS_ALLOWED_ORIGINS` avec l'origine du frontend. |
| Variables non prises en compte en local | Spring Boot ne lit pas `.env` (section 8.4). |
| `SmokeTest` échoue | Docker n'est pas démarré. |
| Génération de bulletin refusée | « Pointages à corriger » ou « absence(s) en attente de décision » : corriger les pointages ou traiter les absences. |
| Clôture de période refusée | Un compte rendu livreur n'est pas clôturé. |

Plus de scénarios dans [`docs/architecture/operations/runbook.md`](docs/architecture/operations/runbook.md#7-gestion-des-incidents).

---

## 19. Limites connues et feuille de route

Le détail factuel est dans [`docs/architecture/README.md`](docs/architecture/README.md#9-constats-et-dette-technique).

### Limites actuelles

| Domaine | Limite |
| --- | --- |
| Échelle | État en mémoire (notifications, limiteur de connexion, courtier WebSocket) : **une seule instance** |
| Qualité | Couverture de tests faible sur les modules financiers (caisse, périodes, ventes, achats) |
| Couplage | `comptabilite` et `reporting` lisent directement les modèles et repositories d'autres modules (le graphe est sans cycle, mais ce couplage reste fort) |
| Exploitation | Pas de métriques ; sauvegardes non automatisées ; pas de haute disponibilité |
| Caisse | Le solde théorique additionne tous les modes de paiement (espèces, mobile money, carte) : règle à trancher |
| Paie | Règles dans le code (pas versionnées en base) ; jours fériés sans API |
| Langue | Messages d'erreur en français uniquement |

### Dette corrigée

Compte administrateur obligatoire pour créer des comptes ; notifications ciblées par rôle ; mode de paiement réel dans le journal de caisse ; CORS et WebSocket configurables ; profil `prod` ; intégration continue ; image Docker non privilégiée ; création automatique de la base Keycloak ; suppression de 111 imports inutiles qui créaient des dépendances cycliques entre modules (désormais interdites par un test). Détail dans [`CHANGELOG.md`](CHANGELOG.md) et [`docs/architecture/architecture-decisions/ADR-index.md`](docs/architecture/architecture-decisions/ADR-index.md).

### Feuille de route proposée

| Horizon | Chantiers |
| --- | --- |
| **Court terme** | Tests des modules financiers (caisse, périodes, ventes, achats) ; décision sur le solde théorique de caisse par mode de paiement ; retirer du dépôt local les sauvegardes `.sql` et dossiers `migration/`, `migration_old/` |
| **Moyen terme** | Remplacer les accès directs de `comptabilite` et `reporting` aux repositories des autres modules par des interfaces `api` ; métriques Micrometer / Prometheus sur un port de gestion ; API de gestion des jours fériés ; règles de paie versionnées par période ; sauvegardes automatisées |
| **Long terme** | Plusieurs instances (état externalisé : Redis, courtier STOMP) ; haute disponibilité PostgreSQL ; internationalisation FR / EN ; paiements électroniques ; comptabilité générale |

## 20. Contribuer

1. Créez une branche à partir de la principale.
2. Travaillez dans le module concerné ; n'utilisez un autre module que par ses packages `api` ou ses événements.
3. Si le schéma change : **nouvelle migration** Flyway, jamais de modification d'une migration existante ; entités et migration dans le même commit.
4. Lancez `mvn test` : `BoulangerieModularityTest` doit rester vert.
5. Ajoutez des tests pour la logique métier, surtout financière.
6. Ne committez jamais `.env`, mots de passe, sauvegardes de base ni fichiers locaux.
7. Ouvrez une *pull request* décrivant le changement et les règles métier touchées.

### Conventions observées dans le code

- Noms de domaine en français (`VenteBoutique`, `CompteRenduLivreur`), termes techniques en anglais.
- DTO en `record` (ou classes Lombok pour le reporting), conversions par MapStruct, services exposés par interface avec implémentation dans `service/impl`.
- Règles d'état dans les entités ; messages d'erreur destinés à l'utilisateur en français.
- Montants en `BigDecimal`, jamais en `double`.

### Définition de « terminé »

- [ ] Les règles métier sont couvertes par des tests.
- [ ] `mvn test` passe, y compris `BoulangerieModularityTest`.
- [ ] La migration (si besoin) est nouvelle et testée sur une base vide.
- [ ] La documentation (`docs/`, ce README) est à jour.
- [ ] Aucun secret ni fichier de données dans le commit.

---

## 21. Licence

À définir : aucune licence n'a encore été choisie. Tant qu'elle n'est pas précisée, tous droits réservés à l'auteur.

---

*Projet maintenu par [Cheikhibra10](https://github.com/Cheikhibra10).*
