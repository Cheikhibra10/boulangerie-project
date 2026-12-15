# Propriété des données

## Principe

La base PostgreSQL est physiquement unique, mais chaque entité possède une responsabilité logique attribuée à un module. Une seule équipe/implémentation ne doit pas modifier directement les données d'un autre module sans utiliser un contrat, un événement ou une transaction explicitement définie.

## Matrice d'ownership

| Donnée | Propriétaire | Consommateurs |
| --- | --- | --- |
| Produits, recettes, ingrédients | `administration` | production, stocks, ventes, achats |
| Stock ingrédients/produits | `stocks` | production, ventes, achats, comptabilité |
| Lots et destinations | `production` | ventes, abonnements, livreurs, reporting |
| Achats et paiements fournisseur | `achats` | stocks, comptabilité, reporting |
| Ventes | `ventes` | production, comptabilité, reporting |
| Abonnements | `abonnements` | production, comptabilité, reporting |
| Comptes livreurs | `livreurs` | production, comptabilité, reporting |
| Caisse, période, dépenses | `comptabilite` | tous les producteurs d'effets financiers |
| Employés, contrats, paie | `rh` | administration, comptabilité |
| Notifications | `notifications` | tous les modules producteurs |
| Audit | `shared` | tous les modules audités |

## Références sans clé étrangère

Les modules évitent les clés étrangères inter-modules pour limiter le couplage physique. Les exemples comprennent les liens de lot vers produit/recette, destination vers abonnement/livreur, vente vers caisse, ligne de vente vers produit, compte livreur vers livreur, bulletin vers période et employé vers utilisateur/livreur.

Le catalogue exact est dans [data-model.md](data-model.md#5-références-entre-modules-sans-clé-étrangère).

## Garanties

- Les clés étrangères fortes sont conservées à l'intérieur d'un même domaine.
- Les identifiants inter-modules sont vérifiés par les lookup APIs ou les services propriétaires.
- Les suppressions passent par les règles du propriétaire.
- Les entités mutables ne sont pas partagées entre modules.
- Toute modification du contrat inter-module est compatible ou documentée par ADR.
