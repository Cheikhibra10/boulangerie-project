# Journal des modifications

## Automatisation : CI/CD sur Render et scripts

- **Déploiement continu de l'API** : `render.yaml` (Blueprint) avec `autoDeployTrigger: checksPass` : Render ne déploie que si la CI GitHub est verte, et la nouvelle version doit répondre sur `/actuator/health` avant de recevoir le trafic. Aucun secret dans Git (`sync: false`). Mise en place : [`docs/architecture/operations/deployment.md`](docs/architecture/operations/deployment.md).
- **Keycloak sur Render** décrit dans le même Blueprint : image officielle en mode production derrière le proxy TLS de Render (`start`, `KC_PROXY_HEADERS`, base dédiée). Déploiement manuel, précédé d'une sauvegarde de sa base.
- **Dependabot** : PR hebdomadaires groupées (Maven, GitHub Actions, Docker) ; les montées de version majeure de Spring Boot restent manuelles.
- **CI** : lancement manuel possible (`workflow_dispatch`).
- **Scripts** (`scripts/`) : `verify.sh` (reproduit la CI), `db-backup.sh` (archive contrôlée, rétention 30 j, chiffrement GPG optionnel, mot de passe jamais exposé dans la liste des processus), `db-restore.sh` (cible explicite, confirmation avant d'écraser). Testés sur PostgreSQL : sauvegarde chiffrée puis restauration identique à la source.
- `.gitignore` : `backups/`, `*.dump`, `*.dump.gpg`. `.gitattributes` : fins de ligne LF pour les `.sh`.

---

## Revue de dette technique

Version corrective centrée sur la **sécurité**, la **modularité** et l'**exploitation**. Les décisions associées sont dans [`docs/architecture/architecture-decisions/ADR-index.md`](docs/architecture/architecture-decisions/ADR-index.md) (ADR-012 à ADR-016).

### ⚠️ Changements incompatibles

| Changement | Qui est concerné | Action |
| --- | --- | --- |
| `POST /api/v1/auth/register` exige le rôle `ADMIN` ; plus d'inscription publique | Tout client qui créait des comptes sans jeton | Appeler la route avec un jeton d'administrateur |
| Seules `login`, `refresh` et `logout` restent publiques sous `/api/v1/auth` | Clients utilisant d'autres routes d'authentification sans jeton | Aucune autre route de ce préfixe n'existe aujourd'hui |
| Les notifications WebSocket sont publiées par **rôle** : `/topic/notifications/{ROLE}` ; l'ancien topic `/topic/notifications` n'existe plus | Frontend abonné à l'ancien topic | S'abonner à un topic par rôle de l'utilisateur (`ADMIN`, `MANAGER`, `CAISSIER`, `GESTIONNAIRE_PRODUCTION`) |
| `GET /api/v1/notifications` ne renvoie que les notifications du rôle de l'appelant ; l'état « lu » est personnel | Frontend affichant les notifications | Aucun changement de contrat, contenu filtré |
| `DELETE /api/v1/notifications` est réservée à `ADMIN` et `MANAGER` | Utilisateurs d'autres rôles | — |

### Sécurité

- Création de comptes réservée aux administrateurs.
- Notifications ciblées par rôle, lecture par utilisateur, abonnement WebSocket contrôlé, publication cliente sur `/topic/**` interdite.
- CORS et origines WebSocket pilotés par `CORS_ALLOWED_ORIGINS`.
- Profil `prod` : Swagger désactivé, pas de SQL dans les logs.
- Conteneur exécuté par un utilisateur non privilégié.

### Correctifs

- Le mouvement de caisse d'une vente enregistre le **mode de paiement réel** (il était toujours `CASH`).

### Architecture

- **Aucune dépendance cyclique entre modules** : 111 imports inutiles supprimés (74 fichiers), graphe en 7 couches.
- Nouveau test `ModuleDependencyCycleTest` qui échoue si un cycle réapparaît.
- Constante inutilisée supprimée (`DEFAULT_SNAPSHOT_RETENTION_MONTHS`).

### Exploitation

- Intégration continue GitHub Actions : tests, vérification de modularité, construction de l'image.
- Docker Compose : création automatique de la base Keycloak, healthcheck fonctionnel (`/actuator/health` publique, statut seul), variable `CORS_ALLOWED_ORIGINS`.
- Image Docker : utilisateur dédié, mémoire de la JVM dimensionnée sur celle du conteneur.
- `.gitignore` : sauvegardes de base (`*backup*.sql`, `*.dump`), variantes `.env.*` (hors `.env.example`), `.m2/`, `NUL`, `migration_old/`.

### Tests ajoutés

`ModuleDependencyCycleTest`, `NotificationAudienceTest`, `NotificationSubscriptionInterceptorTest`.

### Reste à faire

Voir [`docs/architecture/README.md`](docs/architecture/README.md#92-dette-restante) : état en mémoire, couplage direct entre `comptabilite` / `reporting` et les autres modules, tests des modules financiers, solde théorique de caisse par mode de paiement, métriques, internationalisation.
