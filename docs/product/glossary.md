# Règles métier et processus

Ce document décrit **comment la boulangerie est modélisée** : vocabulaire, flux de bout en bout, cycles de vie (machines à états), règles de gestion et formules. Il est établi à partir du code source (entités, services, énumérations) ; les messages d'erreur cités sont ceux renvoyés par l'API.

## Sommaire

1. [Glossaire métier](#1-glossaire-métier)
2. [Flux de bout en bout](#2-flux-de-bout-en-bout)
3. [Cycles de vie](#3-cycles-de-vie)
4. [Règles de gestion par module](#4-règles-de-gestion-par-module)
5. [Formules de calcul](#5-formules-de-calcul)
6. [Événements métier](#6-événements-métier)

---

## 1. Glossaire métier

| Terme | Définition |
| --- | --- |
| **Lot de production** | Une production d'un produit pour un jour donné (un seul lot par produit et par jour) |
| **Sac de farine** | Unité de référence d'une recette : les quantités d'ingrédients de la recette correspondent à un sac ; la production indique le nombre de sacs utilisés |
| **Recette** | Liste versionnée d'ingrédients d'un produit ; elle contient **exactement un** ingrédient farine, mesuré en sacs |
| **Canal de distribution** | Destination d'une partie de la production : `LIVREUR`, `BOUTIQUE`, `RATION_PERSONNELLE`, `AUMONE`, `VENTE_FAST_FOOD`, `ABONNEMENT` |
| **Destination** | Quantité d'un lot affectée à un canal (avec prix unitaire et état du pain `FRAIS` / `GATE`) |
| **Restant** | Produit invendu en fin de journée, enregistré lors de l'inventaire de la boutique |
| **Livreur** | Personne qui livre le pain ; rémunérée par une commission par unité vendue |
| **Compte rendu livreur** | Bilan journalier d'un livreur : quantités livrées, retours, offertes, ventes, commission, dépenses, reliquat et versement |
| **Reliquat** | Somme restant due (par un livreur ou un client abonné) après un versement |
| **Abonnement** | Contrat de livraison régulière regroupant plusieurs clients, rattaché à un livreur |
| **Ligne d'abonnement** | Un client au sein d'un abonnement, avec son prix unitaire et son reliquat |
| **Consommation journalière** | Quantité consommée par un client abonné un jour donné |
| **Versement** | Remise d'argent (d'un livreur ou d'un abonnement) à la boulangerie, qui alimente la caisse |
| **Période comptable** | Un mois civil complet, ouvert puis fermé puis clôturé |
| **Caisse** | Session de caisse ouverte pour la journée, avec un solde initial et un solde physique à la fermeture |
| **Écart de caisse** | Différence entre le solde théorique et le solde physique, à justifier par un motif |
| **Part gérant / part boulangerie** | Répartition du bénéfice distribuable d'une période (30 % / 70 %) |
| **CMP** | Coût moyen pondéré, utilisé pour valoriser le stock d'ingrédients |
| **Bulletin de paie** | Document mensuel de paie d'un employé (voir le [module RH](../../README.md#14-module-rh--règles-de-paie-sénégal)) |

---

## 2. Flux de bout en bout

```mermaid
flowchart LR
    A[Achat fournisseur] -->|"réception"| B[(Stock ingrédients)]
    B -->|"consommation à la finalisation"| C[Lot de production]
    C -->|"quantité réalisée"| D[(Stock produits finis)]
    C -->|"distribution par canal"| E{Canaux}
    E -->|"BOUTIQUE"| F[Vente en boutique]
    E -->|"LIVREUR"| G[Compte rendu livreur]
    E -->|"ABONNEMENT"| H[Consommations des abonnés]
    E -->|"RATION PERSONNELLE / AUMÔNE / FAST FOOD"| I[Autres usages]
    F -->|"paiement"| J[(Caisse)]
    G -->|"versement"| J
    H -->|"versement"| J
    A -->|"paiement fournisseur"| J
    J --> K[Clôture de la période]
    K --> L[Résultat : bénéfice, parts, report]
```

### 2.1 Approvisionnement

1. Un achat est créé avec ses lignes (ingrédient, quantité commandée, prix unitaire).
2. La **réception** (totale ou partielle) augmente le stock d'ingrédients : une entrée de stock ne peut provenir que d'une réception d'achat.
3. Un **retour fournisseur** exige un motif ; un **paiement** ne peut pas dépasser le montant reçu.
4. À la réception, un événement notifie l'équipe ; si un stock passe sous son seuil, une alerte est émise.

### 2.2 Production

1. Le gestionnaire crée un **lot** (produit, recette, sacs de farine utilisés, quantité prévue).
2. À la **finalisation**, le système calcule la consommation d'ingrédients à partir de la recette et du nombre de sacs, vérifie leur disponibilité, les retire du stock, **ajoute** la quantité réalisée au stock du produit fini et passe le lot à `TERMINEE`.
3. La production est ensuite **distribuée** par canal ; la somme distribuée ne peut pas dépasser la quantité réalisée.

### 2.3 Vente en boutique

```mermaid
sequenceDiagram
    actor Caissier
    participant API as VenteController / VenteService
    participant Prod as Production (allocation boutique)
    participant Stock as Stocks
    participant Compta as Comptabilité (listener)
    participant Notif as Notifications

    Caissier->>API: POST /api/ventes (lignes + paiement)
    API->>Prod: vérifier la disponibilité du stock boutique
    API->>API: créer la vente, encaisser (statut PAYEE)
    API->>Prod: enregistrer la consommation boutique
    API->>Stock: décrémenter le stock produit
    API-->>Compta: MouvementCaisseEvent (entrée en caisse)
    Note over API,Compta: même transaction : écriture au plus tard avant le commit
    Compta->>Compta: créer le mouvement de caisse
    API-->>Caissier: 201 vente
    Notif-->>Caissier: notification temps réel (après commit)
```

- Le mouvement de caisse conserve le **mode de paiement réel** de la vente (espèces, mobile money, carte, mixte).
- **Annulation** : réservée aux ventes payées, avec motif obligatoire ; elle restaure le stock et le stock boutique et génère le remboursement en caisse.
- **Retour** : possible sur une vente payée, dans un délai maximal de **10 minutes** ; la quantité retournée ne peut pas dépasser la quantité vendue ; la différence de paiement est remboursée.
- **Inventaire des restants** : en fin de journée, les invendus sont enregistrés sur la fiche de vente (lignes de type `RESTANT`).

### 2.4 Livraison

1. Un **compte rendu** est créé (ou récupéré) pour un livreur et un jour : une ligne par destination `LIVREUR` du livreur.
2. Pour chaque ligne : quantité livrée, quantité d'abonnement, retours, quantité offerte, dépenses du livreur.
3. À la **clôture**, le versement est enregistré, le reliquat final est calculé, le solde du livreur est mis à jour et une entrée de caisse « Versement livreur » est créée.

### 2.5 Abonnements

1. Un abonnement regroupe des clients, avec un prix unitaire par client.
2. Les **consommations** sont saisies jour par jour (une par ligne et par jour) ou importées par fichier **CSV / Excel**, avec validation ligne à ligne.
3. Les **paiements** de clients réduisent le reliquat de leur ligne ; les **versements globaux** créditent le compte de l'abonnement et alimentent la caisse.

### 2.6 Caisse et clôture comptable

1. Une **caisse** est ouverte avec un solde initial (une seule par jour). Chaque vente, remboursement, paiement fournisseur, dépense ou versement crée un **mouvement** (`ENTREE` / `SORTIE`).
2. À la **fermeture**, le caissier saisit le solde physique ; en cas d'écart avec le solde théorique, un **motif est obligatoire**.
3. La **période** (mois civil) est fermée, puis **clôturée** : le système agrège le chiffre d'affaires et les charges, calcule le résultat, répartit le bénéfice, crée des instantanés de stock et reporte la part de la boulangerie sur la période suivante.

---

## 3. Cycles de vie

### Production

```mermaid
stateDiagram-v2
    [*] --> PLANIFIEE: création du lot
    PLANIFIEE --> TERMINEE: finalisation (quantité réalisée > 0)
    TERMINEE --> [*]
```

L'énumération définit aussi `EN_COURS`. Seule une production **planifiée** peut être finalisée.

### Vente en boutique

```mermaid
stateDiagram-v2
    [*] --> OUVERTE
    OUVERTE --> PAYEE: encaissement
    PAYEE --> PAYEE: retour partiel (dans les 10 minutes)
    PAYEE --> ANNULEE: annulation avec motif
    ANNULEE --> [*]
```

### Période comptable

```mermaid
stateDiagram-v2
    [*] --> OUVERTE
    OUVERTE --> FERMEE: fermer
    FERMEE --> OUVERTE: rouvrir
    FERMEE --> CLOTUREE: clôturer (résultat calculé)
    CLOTUREE --> [*]
```

### Caisse et compte rendu livreur

```mermaid
stateDiagram-v2
    direction LR
    [*] --> OUVERTE
    OUVERTE --> FERMEE: fermeture (solde physique, motif si écart)
    FERMEE --> [*]
```

```mermaid
stateDiagram-v2
    direction LR
    [*] --> BROUILLON
    BROUILLON --> CLOTURE: versement enregistré
    CLOTURE --> [*]
```

### Achats

| Axe | États |
| --- | --- |
| Réception | `EN_ATTENTE` → `PARTIELLE` → `COMPLETE` |
| Paiement | `NON_PAYE` → `PARTIEL` → `PAYE` |
| Achat | `ACTIF` (un achat peut être annulé, ce qui le sort du flux) |

### Ressources humaines

```mermaid
stateDiagram-v2
    direction LR
    [*] --> EN_ATTENTE
    EN_ATTENTE --> APPROUVEE: approbation
    EN_ATTENTE --> REFUSEE: refus
    APPROUVEE --> ANNULEE: annulation
    EN_ATTENTE --> ANNULEE: annulation
```

*(Absence : `EN_ATTENTE`, `APPROUVEE`, `REFUSEE`, `ANNULEE`.)*

```mermaid
stateDiagram-v2
    direction LR
    [*] --> BROUILLON
    BROUILLON --> VALIDE: validation
    VALIDE --> PAYE: paiement
    BROUILLON --> ANNULE: annulation
    VALIDE --> ANNULE: annulation
```

*(Bulletin de paie : un bulletin payé ne peut pas être annulé.)*

| Objet | États |
| --- | --- |
| Avance sur salaire | `EN_ATTENTE` → `APPROUVEE` → `DEDUITE` (revient à `APPROUVEE` si le bulletin est annulé ou supprimé) ; `REFUSEE`, `ANNULEE` |
| Contrat | `ACTIF` → `TERMINE` ou `RESILIE` |
| Employé | `ACTIF`, `SUSPENDU`, `SORTI` |
| Présence | `PRESENT`, `ABSENT`, `RETARD`, `CONGE` |

---

## 4. Règles metiers par module

### Administration (référentiels et utilisateurs)

| Règle | Application |
| --- | --- |
| Unicité des libellés | Produit, ingrédient, catégorie de produit, catégorie de dépense : « Un … avec le libellé … existe déjà » ; fournisseur : par nom |
| Produit et ingrédient utilisés | Impossible de **supprimer ou archiver** un produit ayant des recettes actives, ni un ingrédient utilisé dans une recette active |
| Recette | Doit contenir au moins un ingrédient et **exactement un ingrédient farine**, mesuré en sacs ; unique par produit et version ; une recette **active** ne se supprime pas (désactiver d'abord) |
| Utilisateur | Email unique ; le compte est créé dans Keycloak avec un rôle de realm |
| Connexion | 5 tentatives par email et 20 par adresse IP sur 15 minutes, au-delà : HTTP 429 |

### Production

| Règle | Application |
| --- | --- |
| Un lot par produit et par jour | « Cette destination existe déjà pour cette production » en cas de doublon de destination |
| Finalisation | Seulement depuis `PLANIFIEE` ; quantité réalisée strictement positive ; consommation d'ingrédients vérifiée avant retrait du stock |
| Distribution | La somme distribuée ne dépasse pas la quantité réalisée |
| Canal `LIVREUR` | Livreur obligatoire, pas d'abonnement |
| Canal `ABONNEMENT` | Abonnement et livreur obligatoires ; abonnement valide pour ce canal |
| Canal `BOUTIQUE` | Les opérations de vente et de retour ne s'appliquent qu'à ce canal ; « Stock boutique insuffisant » si la quantité demandée dépasse l'allocation ; un retour ne peut pas dépasser la quantité vendue |

### Stocks

| Règle | Application |
| --- | --- |
| Entrées d'ingrédients | Uniquement par réception d'achat |
| Pertes | Motif obligatoire d'**au moins 10 caractères** |
| Seuil d'alerte | Strictement positif ; sous le seuil, un événement `StockSeuilAtteint` est émis |
| Quantités | Toujours strictement positives pour les ajouts, retraits et mouvements |
| Concurrence | Verrouillage optimiste sur les stocks (HTTP 409 en cas de modification concurrente) |
| Clôture | Un instantané de stock par ingrédient est créé à la clôture de la période |

### Ventes

| Règle | Application |
| --- | --- |
| Création | La disponibilité du stock boutique est vérifiée avant la vente |
| Paiement | Le montant payé doit être **exactement** égal au total |
| Annulation | Vente payée uniquement ; motif obligatoire |
| Retour | Vente payée uniquement ; délai maximal de 10 minutes ; quantité retournée ≤ quantité vendue |

### Achats

| Règle | Application |
| --- | --- |
| Réception | La quantité reçue ne dépasse pas la quantité commandée ni la quantité restante ; un refus exige un motif |
| Prix | Le prix unitaire n'est plus modifiable après une réception |
| Lignes | La quantité commandée ne peut pas être inférieure à la quantité déjà reçue ; l'ingrédient d'une ligne ne se modifie pas (supprimer et recréer) |
| Retour | Seulement sur un achat réceptionné ; motif obligatoire ; ne dépasse pas la quantité acceptée |
| Paiement | Montant strictement positif, jamais supérieur au montant reçu |

### Abonnements

| Règle | Application |
| --- | --- |
| Clients | Un client n'est abonné qu'une fois à un abonnement ; « Ce client existe déjà » à la création |
| Consommation | Quantité strictement positive ; une seule par ligne et par jour |
| Abonnement | Dates cohérentes (fin ≥ début) ; un abonnement inactif refuse les opérations |
| Imports CSV / Excel | En-tête attendu, identifiants valides, date et quantité obligatoires, quantité strictement positive, client et ligne cohérents avec l'abonnement |

### Livreurs

| Règle | Application |
| --- | --- |
| Compte rendu | Un par livreur et par jour ; une destination doit appartenir au livreur |
| Quantités | Ne peuvent pas dépasser l'allocation ; une quantité d'abonnement n'est possible que si le livreur dessert un abonnement |
| Clôture | Un compte clôturé n'est plus modifiable |
| Commission | Règle par livreur et par produit avec période de validité ; la clôture d'une règle ferme la période |

### Comptabilité

| Règle | Application |
| --- | --- |
| Période | Elle correspond à un **mois civil complet** |
| Cycle de vie | Une période doit être **fermée** avant d'être clôturée ; seule une période fermée peut être rouverte ; on ne clôture pas sans résultat |
| Clôture | Refusée tant qu'un compte rendu livreur n'est pas clôturé (« saisies incomplètes ») |
| Report | La part de la boulangerie est reportée sur la période suivante |
| Caisse | Une caisse ouverte par jour ; solde physique obligatoire à la fermeture ; motif obligatoire en cas d'écart |
| Mouvements | Montant strictement positif ; un mouvement exige une caisse ouverte |
| Solde théorique | Somme des entrées moins les sorties de la caisse, **tous modes de paiement confondus** (règle à confirmer : un paiement par mobile money ou carte n'entre pas dans le tiroir-caisse) |

### Ressources humaines

Les règles de pointage, de majoration, d'absence et de paie sont détaillées dans le [README, section 14](../../README.md#14-module-rh--règles-de-paie-sénégal). En résumé : semaine légale de 40 h, majorations 15 % / 40 % / 60 % / 100 %, retenues sur absences injustifiées ou refusées, avances déduites du bulletin, anomalies de pointage bloquantes.

---

## 5. Formules de calcul

### Résultat d'une période

```text
Chiffre d'affaires total = abonnements + ventes livreurs + ventes boutique
                           + ventes des restants + autres produits

Bénéfice distribuable    = CA total − charges totales − reliquat livreurs − crédits clients

Part du gérant           = bénéfice distribuable × 30 %
Part de la boulangerie   = bénéfice distribuable × 70 %   (reportée sur la période suivante)
```

Les montants sont arrondis à 2 décimales (`HALF_UP`).

### Compte rendu livreur (par ligne)

```text
Quantité nette        = livrée − abonnement − retours − offerte
Montant de vente      = quantité nette × prix unitaire
Montant de commission = quantité nette × prix de commission
Après déduction       = commission − dépenses du livreur

Reliquat final        = total à verser − montant du versement
```

### Stock

- Valorisation des ingrédients au **coût moyen pondéré** (CMP).
- Consommation de production = quantités de la recette × multiplicateur dérivé du nombre de **sacs de farine** utilisés.

### Paie

Taux horaire = salaire de base ÷ 173,33 ; heures supplémentaires payées en entier avec leur majoration ; majorations de nuit, dimanche de nuit et jours fériés en supplément. Voir le [README](../../README.md#14-module-rh--règles-de-paie-sénégal).

---

## 6. Événements métier

L'application communique entre modules par des événements Spring (voir le [catalogue](../architecture/README.md#5-événements-métier)). Deux effets sont garantis :

- **Écriture comptable atomique** : les mouvements de caisse déclenchés par une vente, un versement de livreur ou un versement d'abonnement sont créés **avant le commit**, dans la même transaction que l'opération métier. Si l'un échoue, l'ensemble est annulé.
- **Notifications après commit** : les notifications en temps réel ne partent qu'une fois la transaction validée, donc jamais pour une opération annulée.
