# Modèle de domaine

## Agrégats et invariants

| Domaine | Entités principales | Invariants |
| --- | --- | --- |
| Administration | `Produit`, `Ingrédient`, `Recette`, `Personne`, `Livreur`, `Utilisateur` | Une recette contient au moins un ingrédient et exactement une farine ; les identifiants métier sont uniques |
| Production | `LotProduction`, `DestinationProduction` | Un lot par produit et par jour ; une somme distribuée ne dépasse pas la réalisation |
| Stocks | `StockProduit`, `StockIngredient`, `MouvementStock`, `StockIngredientSnapshot` | Quantités positives ; verrouillage optimiste ciblé |
| Achats | `Achat`, `LigneAchat`, `PaiementFournisseur` | Quantité reçue bornée ; paiement limité au montant reçu |
| Ventes | `VenteBoutique`, `LigneVenteBoutique`, `Paiement` | Paiement exactement égal au total ; stock suffisant ; retour limité |
| Abonnements | `Abonnement`, `LigneAbonnement`, `ConsommationJournalière`, `CompteAbonnement` | Une consommation par ligne et jour ; dates cohérentes |
| Livreurs | `CommissionRegle`, `CompteLivreur`, `CompteLivreurJournalier`, `LigneCompteLivreur` | Un compte par livreur et jour ; clôture immobilisée |
| Comptabilité | `Caisse`, `MouvementCaisse`, `Periode`, `ResultatPeriode`, `DepensePeriode` | Une caisse par jour ; clôture après fermeture |
| RH | `Employe`, `Contrat`, `Presence`, `Absence`, `AvanceSalaire`, `BulletinPaie` | Une présence par employé/jour ; pointages anormaux bloquants |

## Relations métier principales

- Une recette contient plusieurs ingrédients dont exactement un ingrédient farine.
- Un lot produit une quantité réalisée et génère des destinations par canal.
- Une vente contient des lignes produit et peut créer un mouvement de caisse.
- Un abonnement contient des lignes client et des consommations journalières.
- Un compte rendu livreur agrège les destinations distribuées, retours, offres et dépenses.
- Une période agrège les flux comptables et crée les snapshots de stock.
- Un contrat, des présences, des absences et des avances alimentent le bulletin de paie.

## Frontières transactionnelles

Les opérations suivantes forment une unité atomique dans le système actuel :

- Vente + stock boutique + décrément stock produit + mouvement de caisse.
- Réception d'achat + entrée de stock + statut d'achat.
- Finalisation de production + consommation d'ingrédients + stock produit.
- Clôture livreur + reliquat + versement + mouvement de caisse.
- Versement abonnement + compte abonnement + mouvement de caisse.
- Clôture période + résultat + snapshots + report de bénéfice.

Les effets comptables critiques utilisent `BEFORE_COMMIT`; les notifications et l'audit utilisent `AFTER_COMMIT`.
