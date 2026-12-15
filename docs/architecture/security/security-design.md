# Conception de sécurité

## Actifs

| Actif | Protection |
| --- | --- |
| Comptes utilisateurs | Keycloak, pas de mots de passe applicatifs |
| Jetons | Validation JWT et émetteur exact |
| Données financières | Autorisations par rôle, audit, transactions ACID |
| Données RH | Accès limité aux rôles autorisés et journalisation |
| Secrets | Variables d'environnement ou gestionnaire de secrets, jamais dans Git |
| Notifications | Audience par rôle et état de lecture par utilisateur |

## Authentification

- OIDC est assuré par Keycloak.
- Le backend est un resource server Spring Security.
- Les routes publiques sont limitées à la connexion, au renouvellement, à la déconnexion et à la santé.
- Keycloak fournit les rôles dans `realm_access.roles`.

## Autorisation

| Rôle | Usage principal |
| --- | --- |
| `ADMIN` | Administration globale, utilisateurs, audit |
| `MANAGER` | Exploitation métier, comptabilité, RH et reporting |
| `CAISSIER` | Ventes, caisse et consultation autorisée |
| `GESTIONNAIRE_PRODUCTION` | Production, stocks et référentiels de fabrication |

Les règles exactes sont déclarées par `@PreAuthorize` et doivent être vérifiées dans Swagger.

## Frontières et contre-mesures

- CORS REST et origines WebSocket sont pilotés par `CORS_ALLOWED_ORIGINS`.
- Swagger est désactivé dans le profil `prod`.
- Les sujets STOMP ne sont disponibles que pour les rôles réels de l'utilisateur.
- Aucun client ne peut publier sur les topics serveur.
- Les erreurs d'audit sont journalisées sans annuler l'opération métier.
- Les opérations sensibles sont inscrites dans `audit_logs`.
- Les sauvegardes contenant des données personnelles ou financières doivent être chiffrées.

## Vérification

- Tests d'authentification et d'autorisation.
- Tests de création de compte réservée à `ADMIN`.
- Tests d'accès aux notifications par rôle.
- Détection de secrets dans le dépôt.
- Analyse des dépendances dans la CI.
