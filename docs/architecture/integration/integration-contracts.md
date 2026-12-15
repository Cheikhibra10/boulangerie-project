# Contrats d'intégration et référence REST

## Interface REST

> Document **généré à partir du code source** (annotations `@RequestMapping`, `@PreAuthorize`, `@Operation`). La référence interactive et à jour reste Swagger UI : `http://localhost:8080/swagger-ui.html` (désactivée avec le profil `prod`).

**224 endpoints** répartis sur 12 modules.

## Conventions

| Sujet | Convention |
| --- | --- |
| Authentification | `Authorization: Bearer <JWT Keycloak>` sur toutes les routes sauf celles marquées *publique* (`login`, `refresh`, `logout`, santé) |
| Rôles | `ADMIN`, `MANAGER`, `CAISSIER`, `GESTIONNAIRE_PRODUCTION` (colonne « Rôles ») ; `—` = accessible à tout utilisateur authentifié (notifications, filtrées selon le rôle) |
| Format | JSON, UTF-8 ; dates-heures au format `dd/MM/yyyy HH:mm:ss` (fuseau `Africa/Dakar`) |
| Pagination | Paramètres `page` (à partir de 0), `size`, `sort` ; réponse `PageResponse` : `content`, `number`, `size`, `totalElements`, `totalPages`, `first`, `last` |
| Recherche | `GET .../search` (filtres multicritères, paginé) et `GET .../autocomplete?q=` (suggestions légères) |
| Erreurs | Corps `{ "message": "...", "status": <code> }` — voir le tableau ci-dessous |
| CRUD générique | Huit ressources du module administration héritent de 7 opérations standard (création, lecture, mise à jour totale/partielle, suppression, archivage, restauration), réservées à `MANAGER` et `ADMIN` |
| Santé | `GET /actuator/health` est publique et ne renvoie que le statut (`UP` / `DOWN`) |

### Codes de réponse d'erreur

| Code | Signification | Exemple |
| --- | --- | --- |
| 400 | Requête invalide ou règle métier violée | Montant négatif, stock insuffisant, statut incompatible |
| 401 | Non authentifié | Jeton absent, expiré ou invalide ; identifiants incorrects |
| 403 | Rôle insuffisant | `Accès refusé` |
| 404 | Ressource introuvable | Identifiant inexistant |
| 405 | Méthode non supportée | |
| 409 | Conflit | Modification concurrente (verrouillage optimiste), contrainte d'intégrité, conflit métier |
| 429 | Trop de tentatives de connexion | Limitation du login (15 min) |
| 500 | Erreur interne | Échec de génération d'un export Excel, erreur imprévue |

## Administration (référentiels, utilisateurs, authentification)

*93 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `POST` | `/api/v1/auth/login` *(publique)* | — | Login |
| `POST` | `/api/v1/auth/logout` *(publique)* | — | Logout |
| `POST` | `/api/v1/auth/refresh` *(publique)* | — | Refresh |
| `POST` | `/api/v1/auth/register` | ADMIN | Créer un utilisateur (réservé aux administrateurs) |
| `GET` | `/api/v1/categories-depense` | ADMIN, MANAGER | Lister les catégories de dépense |
| `POST` | `/api/v1/categories-depense` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `DELETE` | `/api/v1/categories-depense/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/categories-depense/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/categories-depense/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/categories-depense/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/categories-depense/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/categories-depense/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `GET` | `/api/v1/categories-produit` | ADMIN, CAISSIER, MANAGER | Lister les catégories de produits |
| `POST` | `/api/v1/categories-produit` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `DELETE` | `/api/v1/categories-produit/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/categories-produit/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/categories-produit/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/categories-produit/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/categories-produit/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/categories-produit/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `POST` | `/api/v1/clients` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `DELETE` | `/api/v1/clients/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/clients/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/clients/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/clients/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/clients/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/clients/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `GET` | `/api/v1/fournisseurs` | ADMIN, MANAGER | Lister les fournisseurs |
| `POST` | `/api/v1/fournisseurs` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `GET` | `/api/v1/fournisseurs/autocomplete` | ADMIN, MANAGER | Autocomplete |
| `GET` | `/api/v1/fournisseurs/search` | ADMIN, MANAGER | Search |
| `DELETE` | `/api/v1/fournisseurs/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/fournisseurs/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/fournisseurs/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/fournisseurs/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/fournisseurs/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/fournisseurs/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `GET` | `/api/v1/ingredients` | ADMIN, GEST. PROD., MANAGER | Lister les ingrédients |
| `POST` | `/api/v1/ingredients` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `GET` | `/api/v1/ingredients/autocomplete` | ADMIN, GEST. PROD., MANAGER | Autocomplété les ingrédients |
| `GET` | `/api/v1/ingredients/search` | ADMIN, GEST. PROD., MANAGER | Rechercher des ingrédients |
| `DELETE` | `/api/v1/ingredients/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/ingredients/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/ingredients/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/ingredients/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/ingredients/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/ingredients/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `GET` | `/api/v1/livreurs` | ADMIN, MANAGER | Lister les livreurs |
| `POST` | `/api/v1/livreurs` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `GET` | `/api/v1/livreurs/actifs` | ADMIN, MANAGER | Lister tous les livreurs actifs |
| `GET` | `/api/v1/livreurs/autocomplete` | ADMIN, MANAGER | Autocomplete |
| `GET` | `/api/v1/livreurs/search` | ADMIN, MANAGER | Search |
| `DELETE` | `/api/v1/livreurs/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/livreurs/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/livreurs/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/livreurs/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/livreurs/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `GET` | `/api/v1/livreurs/{id}/is-active` | ADMIN, MANAGER | Vérifier si un livreur est actif |
| `PUT` | `/api/v1/livreurs/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `GET` | `/api/v1/produits` | ADMIN, CAISSIER, GEST. PROD., MANAGER | Lister les produits |
| `GET` | `/api/v1/produits/autocomplete` | ADMIN, GEST. PROD., MANAGER | Autocomplete |
| `POST` | `/api/v1/produits/consumes` | ADMIN, MANAGER | Create |
| `GET` | `/api/v1/produits/search` | ADMIN, GEST. PROD., MANAGER | Search |
| `DELETE` | `/api/v1/produits/{id}` | ADMIN, MANAGER | Supprimer un produit |
| `GET` | `/api/v1/produits/{id}` | ADMIN, MANAGER | Trouver un produit |
| `PATCH` | `/api/v1/produits/{id}` | ADMIN, MANAGER | Modifier partiellement un produit |
| `PUT` | `/api/v1/produits/{id}` | ADMIN, MANAGER | Update |
| `PATCH` | `/api/v1/produits/{id}/archive` | ADMIN, MANAGER | Archiver un produit |
| `GET` | `/api/v1/recettes` | ADMIN, GEST. PROD., MANAGER | Lister les recettes |
| `POST` | `/api/v1/recettes` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `GET` | `/api/v1/recettes/autocomplete` | ADMIN, GEST. PROD., MANAGER | Autocomplete |
| `GET` | `/api/v1/recettes/produit/{produitId}/active` | ADMIN, MANAGER | Obtenir la recette active d'un produit |
| `GET` | `/api/v1/recettes/produit/{produitId}/has-active` | ADMIN, MANAGER | Vérifier si un produit a une recette active |
| `GET` | `/api/v1/recettes/search` | ADMIN, GEST. PROD., MANAGER | Search |
| `DELETE` | `/api/v1/recettes/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/recettes/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/recettes/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/recettes/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PATCH` | `/api/v1/recettes/{id}/active` | ADMIN, MANAGER | Activer ou désactiver une recette |
| `PUT` | `/api/v1/recettes/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/recettes/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |
| `GET` | `/api/v1/utilisateurs` | ADMIN, MANAGER | Lister les utilisateurs |
| `POST` | `/api/v1/utilisateurs` | ADMIN, MANAGER | Créer une entité (CRUD générique) |
| `GET` | `/api/v1/utilisateurs/email/{email}` | ADMIN, CAISSIER, GEST. PROD., MANAGER | Rechercher un utilisateur par email |
| `GET` | `/api/v1/utilisateurs/exists/{email}` | ADMIN, MANAGER | Vérifier si un email existe déjà |
| `GET` | `/api/v1/utilisateurs/role/{role}` | ADMIN, MANAGER | Lister les utilisateurs par rôle |
| `GET` | `/api/v1/utilisateurs/role/{role}/actifs` | ADMIN, MANAGER | Lister les utilisateurs actifs par rôle (paginé) |
| `DELETE` | `/api/v1/utilisateurs/{id}` | ADMIN, MANAGER | Supprimer une entité (CRUD générique) |
| `GET` | `/api/v1/utilisateurs/{id}` | ADMIN, MANAGER | Obtenir une entité par son identifiant (CRUD générique) |
| `PATCH` | `/api/v1/utilisateurs/{id}` | ADMIN, MANAGER | Mettre à jour partiellement une entité (CRUD générique) |
| `PUT` | `/api/v1/utilisateurs/{id}` | ADMIN, MANAGER | Mettre à jour une entité (CRUD générique) |
| `PUT` | `/api/v1/utilisateurs/{id}/archive` | ADMIN, MANAGER | Archiver une entité (désactivation logique) (CRUD générique) |
| `PUT` | `/api/v1/utilisateurs/{id}/restore` | ADMIN, MANAGER | Restaurer une entité archivée (CRUD générique) |

## Production

*13 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `POST` | `/api/production` | ADMIN, GEST. PROD., MANAGER | Créer un lot de production |
| `GET` | `/api/production/autocomplete` | ADMIN, GEST. PROD., MANAGER | Autocomplétion lots |
| `GET` | `/api/production/destinations` | ADMIN, GEST. PROD., MANAGER | Obtenir les destinations par livreur et date |
| `GET` | `/api/production/destinations/autocomplete` | ADMIN, GEST. PROD., MANAGER | Autocomplétion destinations |
| `GET` | `/api/production/destinations/search` | ADMIN, GEST. PROD., MANAGER | Rechercher des destinations |
| `GET` | `/api/production/lots` | ADMIN, GEST. PROD., MANAGER | Lister les lots de production (paginé) |
| `GET` | `/api/production/lots/search` | ADMIN, GEST. PROD., MANAGER | Rechercher des lots |
| `GET` | `/api/production/lots/{id}` | ADMIN, GEST. PROD., MANAGER | Obtenir un lot par ID |
| `GET` | `/api/production/lots/{id}/destinations` | ADMIN, GEST. PROD., MANAGER | Obtenir les destinations d'un lot |
| `POST` | `/api/production/lots/{id}/distribution` | ADMIN, GEST. PROD., MANAGER | Répartir la production entre les canaux |
| `GET` | `/api/production/mensuel/csv` | ADMIN, MANAGER | Exporter consommation mensuelle csv |
| `GET` | `/api/production/mensuel/excel` | ADMIN, MANAGER | Exporter toutes consommations mensuelles |
| `PATCH` | `/api/production/{id}/finalisation` | ADMIN, GEST. PROD., MANAGER | Enregistrer la quantité réalisée pour un lot |

## Stocks

*9 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/stocks/autocomplete` | ADMIN, GEST. PROD., MANAGER | Rechercher par auto-complétion pour les mouvements de stock |
| `GET` | `/api/v1/stocks/ingredients/{id}/detail` | ADMIN, GEST. PROD., MANAGER | Consulter le stock d'un ingrédient avec historique paginé |
| `PATCH` | `/api/v1/stocks/ingredients/{id}/seuil` | ADMIN, MANAGER | Modifier le seuil d'alerte d'un stock |
| `POST` | `/api/v1/stocks/initial` | ADMIN, MANAGER | Enregistrer un stock initial pour un ingrédient |
| `POST` | `/api/v1/stocks/mouvements` | ADMIN, GEST. PROD., MANAGER | Enregistrer un mouvement de stock |
| `GET` | `/api/v1/stocks/mouvements/search` | ADMIN, GEST. PROD., MANAGER | Rechercher les mouvements de stock (paginé) |
| `GET` | `/api/v1/stocks/produits/{produitId}` | ADMIN, CAISSIER, GEST. PROD., MANAGER | Consulter le stock d'un produit fini |
| `GET` | `/api/v1/stocks/produits/{produitId}/suffisant` | ADMIN, CAISSIER, MANAGER | Vérifier si le stock d'un produit est suffisant |
| `GET` | `/api/v1/stocks/snapshots` | ADMIN, CAISSIER, MANAGER | Consulter les snapshots de stock d'une période |

## Ventes en boutique

*8 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/ventes` | ADMIN, CAISSIER, MANAGER | Consulter les ventes (paginé) |
| `POST` | `/api/ventes` | ADMIN, CAISSIER, MANAGER | Créer une fiche de vente |
| `GET` | `/api/ventes/autocomplete` | ADMIN, CAISSIER, MANAGER | Rechercher des éléments pour l'auto-complétion |
| `GET` | `/api/ventes/search` | ADMIN, CAISSIER, MANAGER | Rechercher des ventes |
| `GET` | `/api/ventes/{id}` | ADMIN, CAISSIER, MANAGER | Obtenir une vente par ID |
| `POST` | `/api/ventes/{id}/inventaire` | ADMIN, CAISSIER, MANAGER | Enregistrer l'inventaire des restants (fin de journée) |
| `POST` | `/api/ventes/{venteId}/annulation` | ADMIN, CAISSIER, MANAGER | Annuler une vente |
| `POST` | `/api/ventes/{venteId}/retours` | ADMIN, CAISSIER, MANAGER | Retourner une vente |

## Achats fournisseurs

*12 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/achats` | ADMIN, MANAGER | Get achats |
| `POST` | `/api/achats` | ADMIN, MANAGER | Creer achat |
| `GET` | `/api/achats/autocomplete` | ADMIN, MANAGER | Autocomplete |
| `PUT` | `/api/achats/lignes/{id}` | ADMIN, MANAGER | Modifier ligne |
| `GET` | `/api/achats/search` | ADMIN, MANAGER | Search |
| `GET` | `/api/achats/{id}` | ADMIN, MANAGER | Get achat |
| `POST` | `/api/achats/{id}/annuler` | ADMIN, MANAGER | Annuler achat |
| `GET` | `/api/achats/{id}/lignes` | ADMIN, MANAGER | Get lignes |
| `POST` | `/api/achats/{id}/lignes` | ADMIN, MANAGER | Ajouter ligne |
| `POST` | `/api/achats/{id}/paiements` | ADMIN, MANAGER | Enregistrer paiement |
| `POST` | `/api/achats/{id}/reception` | ADMIN, MANAGER | Recevoir achat |
| `POST` | `/api/achats/{id}/retour` | ADMIN, MANAGER | Retourner achat |

## Abonnements clients

*11 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/abonnements` | ADMIN, MANAGER | Lister les abonnements (paginé) |
| `POST` | `/api/abonnements` | ADMIN, MANAGER | Créer un abonnement |
| `GET` | `/api/abonnements/autocomplete` | ADMIN, MANAGER | Autocomplétion pour les abonnements |
| `POST` | `/api/abonnements/consommations/mensuel/excel` | ADMIN, MANAGER | Importer consommation mensuelle |
| `POST` | `/api/abonnements/lignes/{id}/consommations` | ADMIN, MANAGER | Enregistrer une consommation journalière |
| `POST` | `/api/abonnements/lignes/{id}/paiements` | ADMIN, MANAGER | Enregistrer un paiement client |
| `GET` | `/api/abonnements/search` | ADMIN, MANAGER | Rechercher des abonnements |
| `POST` | `/api/abonnements/{abonnementId}/consommations/mensuel/excel` | ADMIN, MANAGER | Importer consommation mensuelle |
| `GET` | `/api/abonnements/{id}` | ADMIN, MANAGER | Obtenir un abonnement par ID |
| `POST` | `/api/abonnements/{id}/clients` | ADMIN, MANAGER | Ajouter un client à un abonnement |
| `POST` | `/api/abonnements/{id}/versements` | ADMIN, MANAGER | Enregistrer un versement global pour un abonnement |

## Livreurs

*7 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `POST` | `/api/commissions` | ADMIN, MANAGER | Créer commission pour un livreur |
| `POST` | `/api/comptes-rendus-livreurs` | ADMIN, MANAGER | Créer ou récupérer le compte rendu d'un livreur pour une date |
| `GET` | `/api/comptes-rendus-livreurs/autocomplete` | ADMIN, MANAGER | Rechercher des éléments pour l'auto-complétion |
| `GET` | `/api/comptes-rendus-livreurs/search` | ADMIN, MANAGER | Rechercher des comptes rendus |
| `GET` | `/api/comptes-rendus-livreurs/{id}` | ADMIN, MANAGER | Obtenir un compte rendu par ID |
| `POST` | `/api/comptes-rendus-livreurs/{id}/cloturer` | ADMIN, MANAGER | Clôturer le compte rendu d'un livreur |
| `GET` | `/api/comptes-rendus-livreurs/{livreurId}/historique` | ADMIN, MANAGER | Consulter l'historique des comptes rendus d'un livreur |

## Comptabilité (caisses, périodes, dépenses)

*25 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/depenses` | ADMIN, MANAGER | Get all |
| `POST` | `/api/depenses` | ADMIN, MANAGER | Enregistrer |
| `GET` | `/api/depenses/{id}` | ADMIN, MANAGER | Get |
| `GET` | `/api/periodes` | ADMIN, MANAGER | Lister toutes les périodes (paginated) |
| `POST` | `/api/periodes` | ADMIN, MANAGER | Créer une nouvelle période mensuelle ADMIN-MANAGER |
| `GET` | `/api/periodes/courante` | ADMIN, MANAGER | Obtenir la période ouverte en cours |
| `GET` | `/api/periodes/date` | ADMIN, MANAGER | Obtenir la période pour une date donnée |
| `GET` | `/api/periodes/resultats` | ADMIN, MANAGER | Lister tous les résultats (paginated) |
| `GET` | `/api/periodes/resultats/{periodeId}` | ADMIN, MANAGER | Obtenir le résultat d'une période |
| `GET` | `/api/periodes/statistiques` | ADMIN, MANAGER | Obtenir les statistiques comptables |
| `GET` | `/api/periodes/{id}` | ADMIN, MANAGER | Obtenir une période par ID |
| `POST` | `/api/periodes/{id}/cloturer` | ADMIN, MANAGER | Clôturer une période et générer le résultat |
| `PATCH` | `/api/periodes/{id}/fermer` | ADMIN, MANAGER | Fermer une période (sans clôture) |
| `PATCH` | `/api/periodes/{id}/ouvrir` | ADMIN, MANAGER | Ouvrir une période (réouverture) |
| `GET` | `/api/v1/caisses` | ADMIN, CAISSIER, MANAGER | Lister toutes les caisses (paginé) |
| `GET` | `/api/v1/caisses/autocomplete` | ADMIN, CAISSIER, MANAGER | Rechercher des caisses par Autocomplétion |
| `GET` | `/api/v1/caisses/mouvements/autocomplete` | ADMIN, MANAGER | Rechercher des mouvements de caisse par Autocomplétion |
| `GET` | `/api/v1/caisses/mouvements/search` | ADMIN, MANAGER | Rechercher des mouvements de caisse |
| `POST` | `/api/v1/caisses/ouvrir` | ADMIN, CAISSIER, MANAGER | Ouvrir une caisse |
| `GET` | `/api/v1/caisses/search` | ADMIN, CAISSIER, MANAGER | Rechercher des caisses |
| `GET` | `/api/v1/caisses/{caisseId}/journal` | ADMIN, CAISSIER, MANAGER | Consulter le journal de caisse (paginé) |
| `GET` | `/api/v1/caisses/{id}` | ADMIN, CAISSIER, MANAGER | Obtenir une caisse par ID |
| `POST` | `/api/v1/caisses/{id}/fermer` | ADMIN, CAISSIER, MANAGER | Fermer une caisse |
| `GET` | `/api/v1/comptabilites/mensuel/csv` | ADMIN, MANAGER | Exporter consommation mensuelle csv |
| `GET` | `/api/v1/comptabilites/mensuel/excel` | ADMIN, MANAGER | Exporter toutes consommations mensuelles |

## Ressources humaines et paie

*34 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/absences` | ADMIN, MANAGER | Recherche des absences avec des filtres et pagination |
| `POST` | `/api/v1/absences` | ADMIN, MANAGER | Créer une absence |
| `POST` | `/api/v1/absences/{id}/approuver` | ADMIN, MANAGER | Approuver une absence |
| `POST` | `/api/v1/absences/{id}/refuser` | ADMIN, MANAGER | Refuser une absence |
| `GET` | `/api/v1/avances-salaire` | ADMIN, MANAGER | Rechercher les avances sur salaire |
| `GET` | `/api/v1/avances-salaire/{id}` | ADMIN, MANAGER | Détail d'une avance |
| `POST` | `/api/v1/avances-salaire/{id}/annuler` | ADMIN, MANAGER | Annuler une avance non déduite |
| `POST` | `/api/v1/avances-salaire/{id}/approuver` | ADMIN, MANAGER | Approuver une avance (EN_ATTENTE → APPROUVEE) |
| `POST` | `/api/v1/avances-salaire/{id}/refuser` | ADMIN, MANAGER | Refuser une avance (EN_ATTENTE → REFUSEE) |
| `GET` | `/api/v1/bulletins-paie` | ADMIN, MANAGER | Rechercher des bulletins de paie |
| `DELETE` | `/api/v1/bulletins-paie/{id}` | ADMIN, MANAGER | Supprimer un bulletin de paie |
| `GET` | `/api/v1/bulletins-paie/{id}` | ADMIN, MANAGER | Détail d'un bulletin de paie |
| `POST` | `/api/v1/bulletins-paie/{id}/annuler` | ADMIN, MANAGER | Annuler un bulletin non payé |
| `POST` | `/api/v1/bulletins-paie/{id}/payer` | ADMIN, MANAGER | Marquer comme payé (VALIDE → PAYE) |
| `POST` | `/api/v1/bulletins-paie/{id}/valider` | ADMIN, MANAGER | Valider un bulletin (BROUILLON → VALIDE) |
| `GET` | `/api/v1/contrats` | ADMIN, MANAGER | Rechercher des contrats |
| `POST` | `/api/v1/contrats` | ADMIN, MANAGER | Créer un contrat |
| `GET` | `/api/v1/contrats/autocomplete` | ADMIN, MANAGER | Autocomplete contrats actifs |
| `GET` | `/api/v1/contrats/{id}` | ADMIN, MANAGER | Détail d'un contrat |
| `PUT` | `/api/v1/contrats/{id}` | ADMIN, MANAGER | Mettre à jour un contrat |
| `POST` | `/api/v1/contrats/{id}/resilier` | ADMIN, MANAGER | Résilier un contrat actif |
| `GET` | `/api/v1/employes` | ADMIN, MANAGER | Rechercher employés par des filtres optionnels |
| `POST` | `/api/v1/employes` | ADMIN, MANAGER | [DEPRECATED] Créer un employé |
| `GET` | `/api/v1/employes/autocomplete` | ADMIN, MANAGER | Autocomplete des employés |
| `DELETE` | `/api/v1/employes/{id}` | ADMIN, MANAGER | Sortir un employé (statut SORTI) |
| `GET` | `/api/v1/employes/{id}` | ADMIN, MANAGER | Obtenir un employé par ID |
| `PUT` | `/api/v1/employes/{id}` | ADMIN, MANAGER | Mettre à jour un employé |
| `GET` | `/api/v1/presences` | ADMIN, MANAGER | Rechercher les présences |
| `POST` | `/api/v1/presences` | ADMIN, MANAGER | Enregistrer une présence (pointage du jour) |
| `POST` | `/api/v1/presences/{employeId}/arrivee` | ADMIN, CAISSIER, MANAGER | Pointer l'arrivée |
| `POST` | `/api/v1/presences/{employeId}/depart` | ADMIN, CAISSIER, MANAGER | Pointer le départ (caissier: boutique épuisée) |
| `GET` | `/api/v1/presences/{id}` | ADMIN, MANAGER | Détail d'une présence |
| `GET` | `/api/v1/rh/reports/absences` | ADMIN, MANAGER | Synthèse des absences approuvées |
| `GET` | `/api/v1/rh/reports/masse-salariale` | ADMIN, MANAGER | Masse salariale d'une période |

## Reporting

*5 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/reporting/dashboard` | ADMIN, MANAGER | Obtenir le tableau de bord complet |
| `GET` | `/api/reporting/kpis` | ADMIN, MANAGER | Obtenir les KPIs pour une période |
| `GET` | `/api/v1/reporting/abonnements/consommations/mensuel/csv` | ADMIN, MANAGER | Exporter consommation mensuelle csv |
| `GET` | `/api/v1/reporting/abonnements/consommations/mensuel/excel` | ADMIN, MANAGER | Exporter toutes consommations mensuelles |
| `GET` | `/api/v1/reporting/abonnements/{abonnementId}/consommations/mensuel/excel` | ADMIN, MANAGER | Exporter consommation mensuelle |

## Notifications

*5 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `DELETE` | `/api/v1/notifications` | ADMIN, MANAGER | Vider toutes les notifications (administrateurs et managers) |
| `GET` | `/api/v1/notifications` | — | Lister mes notifications (selon mon rôle) |
| `PATCH` | `/api/v1/notifications/read-all` | — | Marquer toutes mes notifications comme lues |
| `GET` | `/api/v1/notifications/unread-count` | — | Nombre de notifications non lues pour moi |
| `PATCH` | `/api/v1/notifications/{id}/read` | — | Marquer une notification comme lue (pour moi) |

## Audit

*2 endpoints*

| Méthode | Chemin | Rôles | Description |
| --- | --- | --- | --- |
| `GET` | `/api/v1/audit` | ADMIN | Rechercher dans le journal d'audit |
| `GET` | `/api/v1/audit/{entityName}/{entityId}` | ADMIN | Historique complet d'un enregistrement précis |
