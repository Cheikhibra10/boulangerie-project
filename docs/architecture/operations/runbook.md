# Operational Runbook — Boulangerie Project

Ce runbook complète [le guide de déploiement](deployment.md) avec les commandes, vérifications et procédures d'incident.

Ce guide s'adresse à l'équipe qui déploie et fait vivre l'application : déploiement, configuration, sauvegarde, migrations, supervision, incidents et opérations métier récurrentes.

## Sommaire

1. [Composants à exploiter](#1-composants-à-exploiter)
2. [Déploiement](#2-déploiement)
3. [Configuration par environnement](#3-configuration-par-environnement)
4. [Sauvegarde et restauration](#4-sauvegarde-et-restauration)
5. [Migrations de base de données](#5-migrations-de-base-de-données)
6. [Supervision](#6-supervision)
7. [Gestion des incidents](#7-gestion-des-incidents)
8. [Opérations métier récurrentes](#8-opérations-métier-récurrentes)
9. [Sécurité opérationnelle](#9-sécurité-opérationnelle)

---

## 1. Composants à exploiter

| Composant | Rôle | Point d'attention |
| --- | --- | --- |
| API Boulangerie | Application Spring Boot (port 8080) | **Une seule instance** à ce jour (état en mémoire : notifications, limitation de connexion) |
| PostgreSQL | Base `boulangerie` (+ base `keycloak` si Keycloak du Compose) | Sauvegardes, espace disque |
| Keycloak | Identités, rôles, jetons | Realm, client et rôles à configurer ; sauvegarde de sa base |
| Cloudinary | Images des produits | Identifiants à fournir, même factices si inutilisé |

---

## 2. Déploiement

### 2.1 Ordre de démarrage

1. PostgreSQL (la base `keycloak` est créée automatiquement à la première initialisation du volume par le Compose).
2. Keycloak, puis configuration du realm, du client `boulangerie-api` et des rôles.
3. L'API : Flyway applique les migrations en attente au démarrage, puis l'application démarre.

### 2.2 Docker Compose

```bash
docker compose up -d --build
```

La base `keycloak` est créée par `docker/postgres-init/01-keycloak-db.sql` **à la première initialisation du volume**. Si le volume existe déjà : `docker exec -it boulangerie-postgres psql -U <POSTGRES_USER> -d <POSTGRES_DB> -c "CREATE DATABASE keycloak;"`.

### 2.3 Image seule

```bash
docker build -t boulangerie-api .
docker run -d --name boulangerie-api -p 8080:8080 --env-file .env boulangerie-api
```

### 2.4 Plateforme gérée (PaaS)

L'application lit le port dans la variable `PORT` (défaut 8080) et toute sa configuration dans l'environnement : elle se déploie telle quelle sur une plateforme de conteneurs ou de JAR.

### 2.5 Déploiement continu sur Render

Flux de l'API : **pull request → CI → fusion/push dans `master` ou `main` → le job CD appelle le deploy hook Render seulement si les tests et la construction Docker réussissent → Render vérifie `/actuator/health` avant d'envoyer le trafic**. Un déploiement qui échoue (migration en erreur, mauvaise configuration) laisse donc l'ancienne version en service. Les pull requests et les lancements manuels du workflow ne déploient pas.

| Service | Source | Déploiement |
| --- | --- | --- |
| API (`boulangerie-api`) | Dépôt Git + `Dockerfile` | **Automatique** via le deploy hook après réussite de la CI |
| Keycloak (`boulangerie-keycloak`) | Image officielle `quay.io/keycloak/keycloak` | **Manuel** : changement du tag d'image, après sauvegarde de sa base |

**Mise en place (une seule fois), deux options :**

| Option | Quand | Étapes |
| --- | --- | --- |
| **Services existants** | Ils tournent déjà sur Render (cas actuel) | Créer un deploy hook pour l'API dans *Settings → Build & Deploy*, puis enregistrer son URL dans GitHub : *Settings → Secrets and variables → Actions → New repository secret*, nom `RENDER_DEPLOY_HOOK_URL`. Mettre l'Auto-Deploy Render de l'API sur **No** pour éviter un déploiement en double. |
| **Blueprint** (`render.yaml`) | Nouvel environnement reproductible | *New → Blueprint*, choisir le dépôt, saisir une fois les secrets, puis créer un deploy hook pour l'API et l'enregistrer comme secret GitHub `RENDER_DEPLOY_HOOK_URL`. ⚠️ Cela crée de **nouveaux** services facturés selon `plan` et un Keycloak **vide** (sans votre realm) ; pour piloter des services existants, donner à `name` leur nom exact |

À vérifier dans `render.yaml` ou le tableau de bord :

- Le hook doit appartenir au service web de l'API (pas à Keycloak). Traiter son URL comme un secret : toute personne qui la possède peut déclencher un déploiement.
- Dans GitHub, le job `deploy-render` doit apparaître après `build-and-test` et `docker-build`. Il ne s'exécute que sur un push vers `master` ou `main`.
- **Région** identique pour l'API, Keycloak et les bases PostgreSQL (sinon les adresses internes sont injoignables).
- `SPRING_DATASOURCE_URL` et `KC_DB_URL` au format **JDBC** (`jdbc:postgresql://<hôte-interne>:5432/<base>`), pas l'URL `postgres://` de Render. Keycloak utilise sa **propre base** (`keycloak`).
- **Adresses de Keycloak** : `KC_HOSTNAME`, `KEYCLOAK_SERVER_URL` et `KEYCLOAK_ISSUER_URI` utilisent la **même URL publique** `https://<keycloak>.onrender.com`. Si l'émetteur (`iss`) des jetons diffère de `KEYCLOAK_ISSUER_URI`, tous les appels renvoient 401 (voir section 7).
- **Mémoire de Keycloak** : au moins ~1 Go (`plan: standard`). Avec 512 Mo il s'arrête faute de mémoire.
- Côté GitHub : *Settings → Branches → Require status checks* (`build-and-test`, `docker-build`), pour que personne ne fusionne un code rouge.

**Changer la version de Keycloak** : 1) `scripts/db-backup.sh` sur la base `keycloak` ; 2) modifier le tag dans `render.yaml` (ou *Manual Deploy* avec une autre image) ; 3) vérifier la connexion. Keycloak migre sa base au démarrage, **sans retour arrière** : seule la sauvegarde permet de revenir.

**Retour arrière de l'API** : onglet *Deploys* du service, redéployer la version précédente. Cela ne défait **pas** les migrations Flyway : elles doivent rester additives (l'ancien code ignore les nouvelles colonnes et tables).

**Mises à jour de dépendances** : Dependabot (`.github/dependabot.yml`) ouvre chaque lundi des PR groupées (Maven, GitHub Actions, Docker). Elles passent par la CI et ne déploient rien tant qu'elles ne sont pas fusionnées. La version de Keycloak dans `render.yaml` n'est pas suivie par Dependabot.

### 2.6 Scripts

| Script | Rôle |
| --- | --- |
| `scripts/verify.sh [--docker]` | Reproduit la CI en local (tests, modularité, image) avant de pousser |
| `scripts/db-backup.sh` | Sauvegarde une base : archive contrôlée, rétention (30 j par défaut), chiffrement GPG optionnel |
| `scripts/db-restore.sh` | Restaure dans une base **cible explicite**, avec confirmation avant d'écraser |

```bash
# Avant chaque migration, pour la base de l'application ET pour celle de Keycloak
# (URL « External Database URL » de Render, une par base)
DATABASE_URL='postgres://utilisateur:motdepasse@hôte/boulangerie' BACKUP_GPG_RECIPIENT=vous@exemple.sn scripts/db-backup.sh
DATABASE_URL='postgres://utilisateur:motdepasse@hôte/keycloak'    BACKUP_GPG_RECIPIENT=vous@exemple.sn scripts/db-backup.sh

# Vérifier une sauvegarde : restaurer dans une base distincte, jamais d'abord en production
scripts/db-restore.sh backups/boulangerie_2026-12-09_101500.dump.gpg postgres://utilisateur:motdepasse@hôte/boulangerie_restore
```

Sous Windows, utiliser Git Bash ou WSL (`bash scripts/db-backup.sh`) ; `.gitattributes` force les fins de ligne LF des `.sh`. Les sauvegardes vont dans `./backups`, ignoré par Git. Elles contiennent des données financières et personnelles (et, pour Keycloak, des identités) : les chiffrer dès qu'elles quittent votre poste. Les sauvegardes intégrées de Render dépendent du plan de chaque base : à vérifier, elles ne remplacent pas la sauvegarde avant migration.

> ⚠️ Le dépôt ne contient **pas** d'export du realm Keycloak : tout ce qui est configuré (realm, client `boulangerie-api`, rôles) n'existe que dans la base `keycloak`. Sa sauvegarde est donc indispensable.

### 2.7 Vérifications après déploiement

| Contrôle | Commande ou action | Résultat attendu |
| --- | --- | --- |
| Santé | `GET /actuator/health` | `{"status":"UP"}` (route publique, statut seul) |
| Migrations | `SELECT version, success FROM flyway_schema_history ORDER BY installed_rank;` | Toutes les lignes `success = true` |
| Authentification | `POST /api/v1/auth/login` avec un compte de test | Un jeton d'accès |
| Documentation | `/swagger-ui.html` | Page chargée (à désactiver en production) |

---

## 3. Configuration par environnement

### 3.1 Développement

- Profil `dev` (`-Dspring-boot.run.profiles=dev` ou `SPRING_PROFILES_ACTIVE=dev`) : base locale `localhost:5432/boulangerie`, requêtes SQL affichées.
- Keycloak en mode `start-dev` accepté.

### 3.2 Production — liste de contrôle

| Point | Action |
| --- | --- |
| HTTPS | Terminer TLS en amont (reverse proxy, ingress) pour l'API **et** Keycloak |
| Keycloak | Mode `start` (pas `start-dev`), nom d'hôte et URL d'émetteur corrects |
| Secrets | Dans le gestionnaire de secrets de la plateforme ; jamais dans le dépôt |
| Profil | `SPRING_PROFILES_ACTIVE=prod` : Swagger désactivé, pas de SQL dans les logs |
| CORS / WebSocket | `CORS_ALLOWED_ORIGINS` = origines exactes du frontend, séparées par des virgules |
| Mémoire JVM | Déjà bornée par l'image (`-XX:MaxRAMPercentage=75`) : fixer la limite mémoire du conteneur |
| Fuseau | `Africa/Dakar` est déjà fixé pour les dates JSON et la tâche mensuelle |
| Comptes | Remplacer les mots de passe d'administration par défaut |

### 3.3 Variables d'environnement

La liste complète est dans le [README](../../README.md#9-variables-denvironnement) et dans `.env.example`.

---

## 4. Sauvegarde et restauration

### 4.1 Politique recommandée

| Donnée | Fréquence | Rétention |
| --- | --- | --- |
| Base `boulangerie` | Quotidienne, plus une sauvegarde **avant chaque migration** | 30 jours minimum |
| Base `keycloak` | Quotidienne | 30 jours minimum |

La base contient des **données financières et personnelles** : chiffrer les sauvegardes et ne jamais les versionner dans Git.

### 4.2 Sauvegarder

Le script `scripts/db-backup.sh` automatise la commande ci-dessous (contrôle de l'archive, rétention, chiffrement optionnel) : voir [§2.6](#26-scripts).

```bash
pg_dump -U <utilisateur> -h <hôte> -F c -f boulangerie_$(date +%F).dump boulangerie
```

### 4.3 Restaurer

```bash
createdb -U <utilisateur> -h <hôte> boulangerie_restore
pg_restore -U <utilisateur> -h <hôte> -d boulangerie_restore --clean --if-exists boulangerie_2026-01-31.dump
```

Une restauration est **testée régulièrement** sur une base distincte. Au démarrage sur une base restaurée, Flyway applique les migrations manquantes.

---

## 5. Migrations de base de données

### 5.1 Procédure

1. Sauvegarder la base.
2. Déployer la nouvelle version : Flyway applique les migrations au démarrage.
3. Contrôler `flyway_schema_history` (toutes les lignes `success = true`).
4. Si le démarrage échoue sur une migration, **ne pas modifier** le fichier : restaurer la sauvegarde, corriger par une **nouvelle** migration, redéployer.

### 5.2 Règles

- Une migration appliquée est immuable (contrôle du checksum).
- Pas de migration descendante : le retour arrière passe par la sauvegarde ou une migration corrective.
- `ddl-auto=validate` : un écart entre entités et schéma bloque le démarrage avec une erreur explicite.

---

## 6. Supervision

### 6.1 Disponible aujourd'hui

| Signal | Source |
| --- | --- |
| Santé de l'application | `/actuator/health` (statut seul, sans détails) |
| Actions métier sensibles | Logs `INFO` (finalisation de production, clôture de compte rendu) |
| Historique des modifications | Journal d'audit : `GET /api/v1/audit` (rôle `ADMIN`) |
| Tâche mensuelle | Notification `PeriodeAutomatique` (succès ou échec) |
| Alertes de stock | Notification `StockSeuilAtteint` |

### 6.2 À mettre en place

- Collecte des logs centralisée et alerte sur `ERROR`.
- Métriques (Micrometer / Prometheus) : latence, taux d'erreur, pool de connexions, JVM.
- Alerte sur l'échec de la clôture automatique des périodes.
- Surveillance de l'espace disque PostgreSQL et de l'âge de la dernière sauvegarde.

---

## 7. Gestion des incidents

| Symptôme | Diagnostic | Action |
| --- | --- | --- |
| L'application ne démarre pas : `Schema-validation: missing column/table` | Migration non appliquée ou base d'une autre version | Consulter `flyway_schema_history`, appliquer la migration, redémarrer |
| Échec de démarrage : `Migration checksum mismatch` | Une migration appliquée a été modifiée | Rétablir son contenu d'origine ; passer par une nouvelle migration |
| Tous les appels renvoient 401 | Jeton expiré, ou `KEYCLOAK_ISSUER_URI` différent du `iss` du jeton | Comparer l'émetteur du jeton à la configuration (attention aux noms d'hôte `localhost` / conteneur) |
| 403 sur une action autorisée | Rôle de realm manquant dans le jeton | Attribuer le rôle dans Keycloak ; se reconnecter pour obtenir un nouveau jeton |
| 409 sur une caisse, une période ou un stock | Modification concurrente (verrouillage optimiste) | Recharger la ressource et relancer l'opération |
| 429 à la connexion | Limitation de connexion (5 par email, 20 par IP, 15 min) | Attendre 15 minutes ou redémarrer l'application (compteurs en mémoire) |
| Notifications disparues | L'application a redémarré (stockage en mémoire) ou elles ont été vidées par un manager | Normal ; la source de vérité est la base |
| Clôture de période refusée : « saisies incomplètes » | Un compte rendu livreur n'est pas clôturé | Clôturer les comptes rendus du mois puis relancer |
| Bulletin refusé : « Pointages à corriger » | Anomalies de pointage dans la période | Corriger les pointages listés (arrivée / départ manquant, durée anormale, chevauchement) |
| Bulletin refusé : absence(s) en attente | Demandes d'absence non traitées | Approuver ou refuser les absences |
| Keycloak ne démarre pas avec Compose | Volume PostgreSQL créé avant le script d'initialisation : la base `keycloak` n'existe pas | La créer à la main (section 2.2) |
| Abonnement WebSocket refusé (frame `ERROR`) | Topic d'un rôle que l'utilisateur n'a pas, ou ancien topic commun `/topic/notifications` | S'abonner à `/topic/notifications/{ROLE}` pour chaque rôle de l'utilisateur |
| Le navigateur bloque les appels du frontend (CORS) | `CORS_ALLOWED_ORIGINS` vide ou ne contient pas l'origine | Renseigner l'origine exacte (schéma + domaine + port) et redémarrer |

---

## 8. Opérations métier récurrentes

| Fréquence | Opération | Qui | Comment |
| --- | --- | --- | --- |
| Au démarrage de l'exploitation | Créer la **première période** (mois civil complet) | Manager / Admin | `POST /api/periodes` |
| Au démarrage de l'exploitation | Enregistrer les **stocks initiaux** | Manager / Admin | `POST /api/v1/stocks/initial` |
| Chaque jour | **Ouvrir la caisse** (une seule par jour) puis la **fermer** avec le solde physique (motif si écart) | Caissier | `POST /api/v1/caisses/ouvrir`, `POST /api/v1/caisses/{id}/fermer` |
| Chaque jour | **Clôturer** le compte rendu de chaque livreur | Manager / Admin | `POST /api/comptes-rendus-livreurs/{id}/cloturer` |
| Chaque jour | Pointage des employés | Employés / Manager | `POST /api/v1/presences/{employeId}/arrivee` et `/depart` |
| Chaque mois | **Clôture automatique** de la période (1ᵉʳ du mois, 00 h 05) | Système | Surveiller la notification `PeriodeAutomatique` ; en cas d'échec, clôturer manuellement : `PATCH /api/periodes/{id}/fermer` puis `POST /api/periodes/{id}/cloturer` |
| Chaque mois | Traiter les **absences en attente**, puis générer et valider les **bulletins de paie** | Manager / Admin | `/api/v1/absences`, `/api/v1/bulletins-paie` |
| Chaque année (et à chaque annonce) | Renseigner les **jours fériés** (fêtes mobiles confirmées tardivement) | Administrateur technique | `INSERT INTO jours_feries (jour, libelle) VALUES (...)` (pas encore d'API) |

---

## 9. Sécurité opérationnelle

| Sujet | Recommandation |
| --- | --- |
| Secrets | Rotation périodique du secret du client Keycloak, du compte d'administration et de la base ; jamais dans Git |
| Comptes | Revue trimestrielle des utilisateurs et de leurs rôles ; désactiver les comptes inutilisés |
| Accès à la base | Réseau privé, compte applicatif avec les seuls droits nécessaires |
| Sauvegardes | Chiffrées, stockées hors du serveur, accès restreint |
| Mises à jour | Suivre les correctifs de sécurité de Spring Boot, de Keycloak et de l'image de base |
| Dépôt | Ne jamais committer `.env`, sauvegardes `.sql` ou fichiers de configuration locale |
| Audit | Consulter régulièrement le journal d'audit pour les opérations sensibles (paie, caisse, clôtures) |
