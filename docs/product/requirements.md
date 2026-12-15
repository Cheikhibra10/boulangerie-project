# Exigences fonctionnelles

Le système couvre les capacités opérationnelles présentes dans le code : production, approvisionnement, vente, abonnements, livraison, comptabilité, ressources humaines et reporting.

## Exigences principales

| Domaine | Exigences |
| --- | --- |
| Administration | Produits, ingrédients, recettes, fournisseurs, livreurs, clients, catégories et utilisateurs |
| Production | Lots, finalisation, consommation des ingrédients, affectation aux canaux |
| Stocks | Stock initial, mouvements, seuil d'alerte, stock produit fini, coût moyen pondéré |
| Achats | Création, réception, retour, paiement fournisseur |
| Ventes | Vente en boutique, paiement, inventaire des restants, retour et annulation |
| Abonnements | Clients, consommations journalières, paiements et versements |
| Livreurs | Commissions, comptes rendus, clôture et versements |
| Comptabilité | Caisses, mouvements, dépenses, périodes, résultat et partage du bénéfice |
| RH | Employés, contrats, pointage, absences, avances et bulletins de paie |
| Reporting | Tableau de bord, KPI, recherches et exports |
| Transverse | Authentification, autorisation, audit, notifications et observabilité |

## Identifiants actuels

Les identifiants détaillés `FR-ADM`, `FR-PRO`, `FR-STO`, `FR-ACH`, `FR-VEN`, `FR-ABO`, `FR-LIV`, `FR-COM`, `FR-REP`, `FR-RH` et `FR-TRA` sont maintenus dans le [README](../../README.md#3-exigences-fonctionnelles).

## Exigences détaillées

### Administration

| ID | Exigence | Critère d'acceptation |
| --- | --- | --- |
| FR-ADM-01 | Gérer le catalogue des produits | Produit archivable/restaurable, prix cohérents, catégorie valide |
| FR-ADM-02 | Gérer les ingrédients | Unité d'achat obligatoire, seuil d'alerte valide |
| FR-ADM-03 | Gérer les recettes | Une seule farine, au moins un ingrédient, version unique |
| FR-ADM-04 | Gérer les référentiels | Libellés uniques, archivage plutôt que suppression |
| FR-ADM-05 | Créer les utilisateurs | Réservé à `ADMIN`, compte créé dans Keycloak |
| FR-ADM-06 | Authentifier les utilisateurs | Login, refresh et logout avec jeton valide |

### Production et stocks

| ID | Exigence | Critère d'acceptation |
| --- | --- | --- |
| FR-PRO-01 | Planifier un lot | Un seul lot par produit et par jour |
| FR-PRO-02 | Finaliser un lot | Stock d'ingrédients suffisant, quantité réalisée positive |
| FR-PRO-03 | Répartir la production | Somme distribuée inférieure ou égale à la quantité réalisée |
| FR-STO-01 | Consulter les stocks | Stock produit ou ingrédient avec historique lorsque applicable |
| FR-STO-02 | Enregistrer les mouvements | Type, quantité, motif et stock cohérents |
| FR-STO-03 | Émettre une alerte | Seuil atteint ou dépassé |
| FR-STO-04 | Valoriser les stocks | CMP utilisé à la clôture |

### Achats, ventes, abonnements et livreurs

| ID | Exigence | Critère d'acceptation |
| --- | --- | --- |
| FR-ACH-01 | Gérer les achats | Réception, retour et paiement respectent les soldes |
| FR-VEN-01 | Créer une vente | Stock disponible, paiement exact, mouvement de caisse atomique |
| FR-VEN-02 | Inventorier les restants | Quantités enregistrées sur les lignes dédiées |
| FR-VEN-03 | Annuler ou retourner | Motif obligatoire, délai de retour maximum 10 minutes |
| FR-ABO-01 | Gérer les abonnements | Client unique, dates cohérentes |
| FR-ABO-02 | Importer les consommations | CSV/Excel validé ligne par ligne |
| FR-LIV-01 | Gérer les commissions | Période de validité par livreur et produit |
| FR-LIV-02 | Clôturer les comptes rendus | Reliquat calculé, versement et caisse cohérents |

### Comptabilité, RH et reporting

| ID | Exigence | Critère d'acceptation |
| --- | --- | --- |
| FR-COM-01 | Ouvrir et fermer une caisse | Une caisse par jour, solde physique obligatoire |
| FR-COM-02 | Gérer les périodes | Fermeture puis clôture, bénéfice 30/70 |
| FR-RH-01 | Gérer les employés | Contrat, présence, absence et avance cohérents |
| FR-RH-02 | Calculer la paie | Minutes entières, majorations, absences et avances |
| FR-REP-01 | Produire les rapports | KPI, exports CSV/Excel et tableau de bord |
| FR-TRA-01 | Auditer les opérations sensibles | Auteur, horodatage, entité et instantané |

## Règles de traçabilité

- Toute exigence doit être vérifiable par un scénario, une observation ou un test.
- Les règles et limites détaillées sont documentées dans [le glossaire métier](glossary.md).
- Toute évolution incompatible doit préciser l'impact API, les rôles et les données concernées.
