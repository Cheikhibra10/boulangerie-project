# Project Brief — Boulangerie Project

## 1. Vue d'ensemble

- Projet : Boulangerie Project
- Produit : plateforme backend de gestion intégrée d'une boulangerie
- Équipe : équipe réduite
- Stack : Java 21, Spring Boot 3.4, Spring Modulith, PostgreSQL, Keycloak
- Statut : système livré, évolutif, documenté comme projet en production

## 2. Problème

Une boulangerie gère en parallèle la production, les stocks, les ventes en boutique, les achats, les abonnements, les livreurs, la caisse, la comptabilité, les ressources humaines et la paie. Sans système intégré, il est difficile de connaître précisément les quantités produites et vendues, les reliquats, les paiements, les mouvements de caisse, les coûts et les obligations de paie.

Les conséquences principales sont les pertes de stock, les écritures comptables incohérentes, les droits excessifs, les erreurs de paie et l'absence de traçabilité.

## 3. Objectifs

| ID | Objectif | Résultat attendu |
| --- | --- | --- |
| O-01 | Centraliser les activités | Un même système couvre production, vente, achat, abonnement, livraison, finance et RH |
| O-02 | Fiabiliser l'argent et le stock | Transactions ACID, montants décimaux, verrouillage optimiste et contrôles métier |
| O-03 | Tracer les actions sensibles | Audit JPA, auteur, horodatage et notification |
| O-04 | Séparer les responsabilités | Monolithe modulaire avec dépendances vérifiées |
| O-05 | Piloter l'activité | Tableau de bord, KPI, exports, alertes de stock |
| O-06 | Appliquer les règles sénégalaises de paie | Calcul en minutes entières, majorations, absences et avances |

## 4. Hors périmètre

- Application frontend complète : ce dépôt fournit principalement le backend, Swagger et les WebSockets.
- Comptabilité générale légale complète : plan comptable, TVA et déclarations fiscales.
- Interface interne de paiement mobile money ou carte.
- Bus de messages externe ou stockage événementiel distribué.
- Haute disponibilité avec plusieurs instances applicatives.
- Interface d'administration de tous les jours fériés : une API reste à réaliser.

## 5. Utilisateurs et parties prenantes

| Acteur | Besoin principal | Interactions |
| --- | --- | --- |
| Administrateur | Contrôle global et sécurité | Utilisateurs, rôles, audit, configuration |
| Manager | Pilotage opérationnel | Référentiels, achats, abonnements, livreurs, comptabilité, RH |
| Caissier | Encaissement quotidien | Ventes, restants, caisse, consultation produit |
| Gestionnaire de production | Exécution de la production | Lots, distributions, stocks, recettes |
| Employé | Pointage | Arrivée, départ, absences |
| PostgreSQL / Keycloak / Cloudinary | Services externes | Données, identité et images |

## 6. Contraintes

- Java 21, Spring Boot 3.4.0, Spring Modulith 1.4.4.
- PostgreSQL 15 ou supérieur, migrations exclusivement par Flyway.
- Keycloak 26 pour l'authentification et les rôles.
- Docker, Docker Compose, GitHub Actions et Render.
- Fuseau métier `Africa/Dakar`.
- Messages métier en français.
- Une seule base applicative et une base Keycloak séparée.
- Une seule instance applicative pour les mécanismes en mémoire.

## 7. Hypothèses

| Hypothèse | Validation |
| --- | --- |
| Les processus comptables sont suffisamment associés pour un monolithe modulaire | Vérifier les dépendances et les tests de cohérence |
| PostgreSQL fournit toutes les garanties de transaction nécessaires | Conserver les invariants dans les transactions et tests |
| Keycloak reste disponible pendant les opérations | Sauvegarder la base, surveiller l'émetteur et publier des procédures d'incident |
| La paie sénégalaise peut être codée dans `LaborRules.senegal()` | Faire valider les règles par un référent métier |

## 8. Mesures de succès

| Mesure | Cible |
| --- | --- |
| Opération financière ou vente avec écriture partielle | Zéro |
| Conflit concurrent perdu sur une ressource verrouillée | Zéro : rejet HTTP 409 |
| Boucle de dépendance entre modules | Zéro : build bloquant |
| Migration appliquée après modification | Zéro : Flyway immuable |
| Route sensible accessible sans rôle suffisant | Zéro |
| Restauration testée sur base distincte | Avant chaque changement de schéma sensible |

## 9. Questions ouvertes

| Question | Décision requise |
| --- | --- |
| Le solde théorique de caisse doit-il séparer les modes de paiement ? | Règle comptable à confirmer |
| Les règles de paie doivent-elles devenir des données versionnées par période ? | Produit métier à arbitrer |
| Un stockage partagé remplacera-t-il les mécanismes en mémoire ? | Nécessaire avant toute mise à l'échelle horizontale |
