# Modèle de données

Base **PostgreSQL**, schéma géré exclusivement par **Flyway** (`src/main/resources/db/migration`). Hibernate est en mode `validate` : il vérifie que le schéma correspond aux entités mais ne le modifie jamais.

- **48 tables** : 40 dans la migration de référence V1, puis `audit_logs` (V3), 6 tables RH (V7, V8) et `jours_feries` (V11).
- **82 index** de performance ajoutés par V5.

## Sommaire

1. [Conventions](#1-conventions)
2. [Inventaire des tables par domaine](#2-inventaire-des-tables-par-domaine)
3. [Diagrammes entité-relation](#3-diagrammes-entité-relation)
4. [Contraintes d'unicité](#4-contraintes-dunicité)
5. [Références entre modules sans clé étrangère](#5-références-entre-modules-sans-clé-étrangère)
6. [Stratégie d'index](#6-stratégie-dindex)
7. [Historique des migrations](#7-historique-des-migrations)

---

## 1. Conventions

| Sujet | Convention |
| --- | --- |
| Identifiants | `BIGSERIAL` (clé primaire `id`), générés par la base (`GenerationType.IDENTITY`) |
| Audit | Toute entité qui hérite de `AbstractAuditingEntity` porte `created_at`, `updated_at`, `created_by`, `updated_by` (alimentés par Spring Data JPA Auditing) |
| Journal d'audit | Chaque création, modification ou suppression d'une telle entité produit une ligne dans `audit_logs` (instantané des champs scalaires), écrite **après** validation de la transaction |
| Verrouillage optimiste | Colonne `version BIGINT` sur `caisses`, `periodes`, `stock_produit` et `stock_ingredients` (V4). Une modification concurrente renvoie HTTP 409 |
| Suppression logique | Les référentiels portent un booléen `actif` (archivage / restauration) au lieu d'être supprimés |
| Montants | `NUMERIC`, calculés en `BigDecimal` : échelle **2** et arrondi `HALF_UP` pour l'argent, échelle **3** pour les quantités de stock |
| Héritage | `personnes` (nom, prénom, téléphone, actif) est la table parente de `livreurs` et `fournisseurs` (même `id`). `TransactionMonetaire` est une classe mère commune des tables de paiement (`paiements`, `paiements_fournisseurs`, `paiements_abonnement`, `versements_abonnement`, `versement_livreurs`, `mouvements_caisse`) |
| Dates | `DATE` pour les jours métier, `TIMESTAMPTZ` / `Instant` pour les horodatages ; fuseau métier `Africa/Dakar` |

---

## 2. Inventaire des tables par domaine

| Domaine (module) | Tables |
| --- | --- |
| **Référentiels** (`administration`) | `personnes`, `livreurs`, `fournisseurs`, `utilisateurs`, `clients`, `categories_produit`, `categories_depense`, `produits`, `ingredients`, `recettes`, `recette_ingredients` |
| **Production** (`production`) | `lots_production`, `destinations_production` |
| **Stocks** (`stocks`) | `stock_ingredients`, `stock_produit`, `mouvements_stock`, `stock_initial`, `stock_ingredient_snapshots` |
| **Ventes** (`ventes`) | `ventes_boutique`, `lignes_vente_boutique`, `paiements` |
| **Achats** (`achats`) | `achats`, `lignes_achat`, `paiements_fournisseurs` |
| **Abonnements** (`abonnements`) | `abonnements`, `lignes_abonnement`, `comptes_abonnement`, `consommations_journalieres`, `paiements_abonnement`, `versements_abonnement` |
| **Livreurs** (`livreurs`) | `commissions_regle`, `comptes_livreur`, `comptes_livreur_journalier`, `lignes_compte_livreur`, `versement_livreurs` |
| **Comptabilité** (`comptabilite`) | `caisses`, `mouvements_caisse`, `periodes`, `resultat_periode`, `depenses_periode` |
| **Ressources humaines** (`rh`) | `employes`, `contrats`, `presences`, `absences`, `avances_salaire`, `bulletins_paie`, `jours_feries` |
| **Transverse** (`shared`) | `audit_logs` |

### Rôle des tables principales

| Table | Rôle |
| --- | --- |
| `produits` | Produits vendus : libellé, image, prix détail / gros / livreur, type, catégorie |
| `recettes`, `recette_ingredients` | Recette versionnée d'un produit ; quantités d'ingrédients pour un « sac de farine » de référence |
| `lots_production` | Une production par produit et par jour : sacs de farine utilisés, quantité prévue et réalisée, statut |
| `destinations_production` | Répartition d'un lot par **canal** (livreur, boutique, ration personnelle, aumône, vente fast-food, abonnement), avec état du pain, quantité, prix, quantité consommée |
| `stock_produit`, `stock_ingredients` | Stock courant (quantité, valeur, seuil d'alerte) avec verrouillage optimiste |
| `mouvements_stock` | Historique des mouvements d'ingrédients (réception d'achat, consommation de production, perte, retour fournisseur, ajustement) |
| `stock_initial`, `stock_ingredient_snapshots` | Stock d'ouverture et instantané de stock à la clôture d'une période (coût moyen pondéré) |
| `ventes_boutique`, `lignes_vente_boutique`, `paiements` | Vente en boutique, ses lignes (normales ou « restant ») et son paiement |
| `achats`, `lignes_achat`, `paiements_fournisseurs` | Commande fournisseur, quantités commandées / reçues / retournées, paiements |
| `abonnements`, `lignes_abonnement` | Un abonnement regroupe des clients ; une ligne = un client avec son prix unitaire et son reliquat |
| `consommations_journalieres` | Quantité consommée par ligne et par jour |
| `comptes_abonnement`, `versements_abonnement`, `paiements_abonnement` | Solde et mouvements d'argent d'un abonnement |
| `commissions_regle` | Commission par unité, par livreur et par produit, avec dates de validité |
| `comptes_livreur`, `comptes_livreur_journalier`, `lignes_compte_livreur`, `versement_livreurs` | Solde d'un livreur, compte rendu journalier (reliquat, total à verser) et versement associé |
| `caisses`, `mouvements_caisse` | Caisse ouverte / fermée avec écart ; journal des entrées et sorties |
| `periodes`, `resultat_periode`, `depenses_periode` | Mois comptable, son résultat et ses dépenses |
| `employes`, `contrats`, `presences`, `absences`, `avances_salaire`, `bulletins_paie` | Cœur du module RH et de la paie |
| `jours_feries` | Jours fériés (influencent la majoration de paie) |
| `audit_logs` | Journal d'audit (entité, identifiant, action, auteur, date, instantané JSON) |

---

## 3. Diagrammes entité-relation

> Les lignes pleines sont des clés étrangères réelles. Les lignes en pointillés sont des **références par identifiant sans contrainte** (voir [section 5](#5-références-entre-modules-sans-clé-étrangère)).

### 3.1 Référentiels, production et stocks

```mermaid
erDiagram
    CATEGORIE_PRODUIT ||--o{ PRODUIT : classe
    PRODUIT ||--o{ RECETTE : "a des versions"
    RECETTE ||--o{ RECETTE_INGREDIENT : contient
    INGREDIENT ||--o{ RECETTE_INGREDIENT : "entre dans"
    PRODUIT ||--|| STOCK_PRODUIT : "stock courant"
    INGREDIENT ||--|| STOCK_INGREDIENT : "stock courant"
    INGREDIENT ||--o{ MOUVEMENT_STOCK : "historique"
    INGREDIENT ||--o{ STOCK_INITIAL : "ouverture"
    INGREDIENT ||--o{ STOCK_INGREDIENT_SNAPSHOT : "instantané"
    LOT_PRODUCTION ||--o{ DESTINATION_PRODUCTION : "réparti en"
    LOT_PRODUCTION }o..|| PRODUIT : "produit_id"
    LOT_PRODUCTION }o..|| RECETTE : "recette_id"
    MOUVEMENT_STOCK }o..o| LOT_PRODUCTION : "lot_production_id"

    PRODUIT {
        bigint id PK
        string libelle
        decimal prix_detail
        decimal prix_gros
        decimal prix_livreur
        string type_produit
        boolean actif
    }
    RECETTE {
        bigint id PK
        int version
        decimal rendement
        boolean actif
    }
    LOT_PRODUCTION {
        bigint id PK
        date date
        decimal sacs_farine_utilises
        decimal quantite_prevue
        decimal quantite_realisee
        string statut
    }
    DESTINATION_PRODUCTION {
        bigint id PK
        string canal
        string etat_pain
        decimal quantite
        decimal prix_unitaire
    }
    STOCK_INGREDIENT {
        bigint id PK
        decimal quantite
        decimal valeur_totale
        decimal seuil_alerte
        bigint version
    }
```

### 3.2 Ventes et achats

```mermaid
erDiagram
    UTILISATEUR ||--o{ VENTE_BOUTIQUE : "encaisse"
    VENTE_BOUTIQUE ||--o{ LIGNE_VENTE_BOUTIQUE : contient
    VENTE_BOUTIQUE ||--o| PAIEMENT : "réglée par"
    VENTE_BOUTIQUE }o..|| CAISSE : "caisse_id"
    LIGNE_VENTE_BOUTIQUE }o..|| PRODUIT : "produit_id"

    FOURNISSEUR ||--o{ ACHAT : "livre"
    ACHAT ||--o{ LIGNE_ACHAT : contient
    ACHAT ||--o{ PAIEMENT_FOURNISSEUR : "réglé par"
    INGREDIENT ||--o{ LIGNE_ACHAT : "acheté"

    VENTE_BOUTIQUE {
        bigint id PK
        date date
        string statut
        decimal total
        string motif_annulation
    }
    ACHAT {
        bigint id PK
        string statut_reception
        string statut_paiement
        decimal montant_total
        decimal montant_paye
    }
    LIGNE_ACHAT {
        bigint id PK
        decimal quantite_commandee
        decimal quantite_recue
        decimal quantite_retournee
        decimal prix_unitaire
    }
```

### 3.3 Abonnements et livreurs

```mermaid
erDiagram
    ABONNEMENT ||--o{ LIGNE_ABONNEMENT : "regroupe"
    CLIENT ||--o{ LIGNE_ABONNEMENT : "souscrit"
    LIGNE_ABONNEMENT ||--o{ CONSOMMATION_JOURNALIERE : "consomme"
    LIGNE_ABONNEMENT ||--o{ PAIEMENT_ABONNEMENT : "paie"
    ABONNEMENT ||--|| COMPTE_ABONNEMENT : "solde"
    COMPTE_ABONNEMENT ||--o{ VERSEMENT_ABONNEMENT : "reçoit"
    ABONNEMENT }o..o| LIVREUR : "livreur_id"

    LIVREUR ||..o{ COMPTE_LIVREUR_JOURNALIER : "livreur_id"
    LIVREUR ||..|| COMPTE_LIVREUR : "livreur_id"
    COMPTE_LIVREUR_JOURNALIER ||--o{ LIGNE_COMPTE_LIVREUR : "détaille"
    COMPTE_LIVREUR_JOURNALIER ||--o| VERSEMENT_LIVREUR : "clôturé par"
    LIGNE_COMPTE_LIVREUR }o..|| DESTINATION_PRODUCTION : "destination_id"
    COMMISSION_REGLE }o..|| LIVREUR : "livreur_id"
    COMMISSION_REGLE }o..|| PRODUIT : "produit_id"

    LIGNE_ABONNEMENT {
        bigint id PK
        decimal prix_unitaire
        decimal reliquat
    }
    COMPTE_LIVREUR_JOURNALIER {
        bigint id PK
        date date
        decimal reliquat_report
        decimal total_a_verser
        decimal reliquat_fin
        string statut
    }
    LIGNE_COMPTE_LIVREUR {
        bigint id PK
        decimal qte_livree
        decimal qte_abonnement
        decimal retours
        decimal qte_offerte
        decimal montant_vente
        decimal montant_commission
    }
```

### 3.4 Comptabilité

```mermaid
erDiagram
    UTILISATEUR ||--o{ CAISSE : "ouvre / ferme"
    CAISSE ||--o{ MOUVEMENT_CAISSE : "journal"
    PERIODE ||--o| RESULTAT_PERIODE : "produit"
    PERIODE ||--o{ DEPENSE_PERIODE : "contient"
    MOUVEMENT_CAISSE ||--o| DEPENSE_PERIODE : "matérialise"
    CATEGORIE_DEPENSE ||--o{ DEPENSE_PERIODE : "classe"
    PERIODE ||..o{ STOCK_INITIAL : "periode_id"
    PERIODE ||..o{ STOCK_INGREDIENT_SNAPSHOT : "periode_id"

    CAISSE {
        bigint id PK
        decimal solde_initial
        decimal solde_final
        decimal solde_physique
        string motif_ecart
        string statut
        bigint version
    }
    MOUVEMENT_CAISSE {
        bigint id PK
        string type_mouvement
        string sens
        decimal montant
    }
    PERIODE {
        bigint id PK
        date date_debut
        date date_fin
        string statut
        decimal benefice_report
        bigint version
    }
    RESULTAT_PERIODE {
        bigint id PK
        decimal ca_abonnements
        decimal ca_ventes_livreurs
        decimal ca_ventes_boutique
        decimal total_charges
        decimal part_gerant
        decimal part_boulangerie
    }
```

### 3.5 Ressources humaines

```mermaid
erDiagram
    EMPLOYE ||--o{ CONTRAT : "est lié par"
    EMPLOYE ||--o{ PRESENCE : "pointe"
    EMPLOYE ||--o{ ABSENCE : "déclare"
    EMPLOYE ||--o{ AVANCE_SALAIRE : "demande"
    EMPLOYE ||--o{ BULLETIN_PAIE : "reçoit"
    CONTRAT ||--o{ BULLETIN_PAIE : "base du calcul"
    BULLETIN_PAIE }o..o{ AVANCE_SALAIRE : "bulletin_id"
    EMPLOYE }o..o| UTILISATEUR : "utilisateur_id"
    EMPLOYE }o..o| LIVREUR : "livreur_id"

    EMPLOYE {
        bigint id PK
        string matricule
        string statut
        date date_embauche
        date date_sortie
    }
    CONTRAT {
        bigint id PK
        string type
        string equipe
        int jour_repos
        decimal salaire_base
        string statut
    }
    PRESENCE {
        bigint id PK
        date date
        string statut
        time heure_arrivee
        time heure_depart
        boolean depart_lendemain
    }
    BULLETIN_PAIE {
        bigint id PK
        decimal salaire_brut
        decimal primes
        decimal retenues
        decimal net_a_payer
        string statut
    }
```

---

## 4. Contraintes d'unicité

| Table | Colonnes | Règle garantie |
| --- | --- | --- |
| `recettes` | `produit_id`, `version` | Une seule recette par produit et par numéro de version |
| `recette_ingredients` | `recette_id`, `ingredient_id` | Un ingrédient apparaît une fois par recette |
| `lots_production` | `date`, `produit_id` | Une production par produit et par jour |
| `lignes_abonnement` | `abonnement_id`, `client_id` | Un client n'est abonné qu'une fois au même abonnement |
| `consommations_journalieres` | `ligne_id`, `date` | Une consommation par ligne et par jour |
| `comptes_livreur_journalier` | `livreur_id`, `date` | Un compte rendu par livreur et par jour |
| `stock_initial` | `periode_id`, `ingredient_id` | Un stock initial par ingrédient et par période |
| `bulletins_paie` | `employe_id`, `periode_id` | Un seul bulletin par employé et par période |
| `presences` | `employe_id`, `date` | Une présence par employé et par jour |
| `employes` | `matricule` (index unique partiel) | Matricule unique quand il est renseigné |

---

## 5. Références entre modules sans clé étrangère

Pour garder les modules découplés, un module référence souvent une entité d'un autre module **par son identifiant seul**, sans contrainte `FOREIGN KEY`. L'intégrité est alors garantie par l'application (les API `*LookupApi` vérifient l'existence), pas par la base.

| Table | Colonnes (référence par identifiant) |
| --- | --- |
| `abonnements` | `livreur_id` |
| `commissions_regle` | `livreur_id`, `produit_id` |
| `comptes_livreur`, `comptes_livreur_journalier` | `livreur_id` |
| `destinations_production` | `abonnement_id`, `livreur_id`, `produit_id` |
| `lignes_compte_livreur` | `destination_id` |
| `lignes_vente_boutique` | `produit_id` |
| `lots_production` | `produit_id`, `recette_id` |
| `mouvements_stock` | `ligne_achat_id`, `lot_production_id` |
| `stock_initial`, `stock_ingredient_snapshots` | `periode_id` |
| `ventes_boutique` | `caisse_id` |
| `employes` | `utilisateur_id`, `livreur_id` |
| `bulletins_paie` | `periode_id` |
| `avances_salaire` | `bulletin_id` |

**Compromis assumé** : on gagne en indépendance entre modules, on perd la garantie de la base contre les identifiants orphelins. Toute suppression d'une entité référencée doit donc passer par la couche service.

---

## 6. Stratégie d'index

La migration V5 ajoute **82 index** selon quatre schémas :

| Schéma | Exemples |
| --- | --- |
| Colonnes de clé étrangère | `lignes_achat(achat_id)`, `lignes_abonnement(client_id)` |
| Colonnes de statut ou d'état | `achats(statut_reception)`, `caisses(statut)`, `lots_production(statut)` |
| Colonnes de date | `consommations_journalieres(date)`, `mouvements_stock(date)`, `caisses(date_ouverture)` |
| Index composites pour les requêtes fréquentes | `comptes_livreur_journalier(livreur_id, date)`, `destinations_production(date, canal)`, `mouvements_caisse(caisse_id, created_at)`, `audit_logs(entity_name, entity_id, performed_at)`, `produits(actif, categorie_id)` |

Les migrations RH ajoutent leurs propres index (`presences`, `absences`, `bulletins_paie`…).

---

## 7. Historique des migrations

| Version | Contenu |
| --- | --- |
| V1 | Schéma initial (*baseline*) : 40 tables |
| V2 | `destinations_production.etat_pain` (valeur `FRAIS` pour l'existant) |
| V3 | `audit_logs` |
| V4 | Colonne `version` (verrouillage optimiste) sur stocks, caisses, périodes |
| V5 | 82 index de performance |
| V6 | Suppression de la conversion d'unité des ingrédients : le stock est suivi dans l'unité d'achat ; reconversion des quantités déjà en base |
| V7 | `employes`, `absences` |
| V8 | `contrats`, `bulletins_paie`, `presences`, `avances_salaire` |
| V9 | Matricule facultatif + unicité partielle |
| V10 | `contrats.equipe`, `contrats.jour_repos` |
| V11 | `presences.depart_lendemain`, `jours_feries`, détail des heures et des primes sur `bulletins_paie` |

**Règles de gestion des migrations**

1. Une migration appliquée n'est **jamais modifiée** (Flyway contrôle son checksum).
2. Toute évolution du schéma = un nouveau fichier `V{n+1}__description.sql` (prochaine version : **V12**).
3. Une migration qui transforme des données (comme V6) doit convertir les données **avant** de supprimer les colonnes sources.
4. Les entités JPA et la migration sont modifiées dans le même commit, car `ddl-auto=validate` échoue au démarrage au moindre écart.
