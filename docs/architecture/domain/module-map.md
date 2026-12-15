# Carte des modules

## Responsabilités

| Module | Responsabilité | API/contrats publics |
| --- | --- | --- |
| `shared` | Sécurité, audit, exceptions, pagination, WebSocket, types communs | Composants transverse |
| `administration` | Référentiels, utilisateurs, Keycloak, images | `ProduitApi`, `ProduitLookupApi`, `LivreurLookupApi`, `UtilisateurLookupApi` |
| `stocks` | Stocks ingrédients/produits, mouvements, snapshots | `StockManagement`, `SnapshotServiceApi` |
| `production` | Lots, recettes, destinations | `ProductionAllocationApi`, `DistributionServiceApi`, `VenteBoutiqueApi` |
| `achats` | Achats, réception, retour, paiements fournisseur | Événements d'achat |
| `ventes` | Vente, retours, annulations | `LigneVenteBoutiqueStatisticsApi` |
| `abonnements` | Abonnements, consommations, paiements | `AbonnementApi`, `AbonnementStatisticsApi` |
| `livreurs` | Commissions, comptes rendus, versements | `LivreurStatisticsApi` |
| `comptabilite` | Caisse, périodes, dépenses, résultat | `PeriodeLookupApi`, `AccountingPeriodApi`, `CaisseApi`, `FinanceOperations`, `FinanceStatistics` |
| `rh` | Employés, contrats, pointage, absences, paie | Services internes |
| `reporting` | Tableau de bord, KPI, exports | Services internes |
| `notifications` | Audience, stockage, diffusion STOMP | Contrôleurs et services internes |

## Graphe réel

```mermaid
flowchart LR
    abonnements --> administration
    abonnements --> production
    achats --> administration
    achats --> stocks
    comptabilite --> abonnements
    comptabilite --> administration
    comptabilite --> livreurs
    comptabilite --> stocks
    comptabilite --> ventes
    livreurs --> abonnements
    livreurs --> administration
    livreurs --> production
    production --> administration
    production --> stocks
    reporting --> abonnements
    reporting --> achats
    reporting --> administration
    reporting --> comptabilite
    reporting --> livreurs
    reporting --> production
    reporting --> stocks
    reporting --> ventes
    rh --> administration
    rh --> comptabilite
    rh --> production
    stocks --> administration
    ventes --> administration
    ventes --> production
    ventes --> stocks
```

## Règles de dépendance

- Chaque module déclare les dépendances autorisées dans `package-info.java`.
- Les imports sont contrôlés par `ModuleDependencyCycleTest`.
- Les contrats externes sont placés dans `api`, `dto` ou `event`.
- `internal` n'est pas un contrat inter-module.
- Les références inter-modules sont réalisées par identifiant lorsqu'une entité complète n'est pas nécessaire.
- Les imports directs de modèles/repositories d'autres modules constituent une dette technique identifiée.
- Tout cycle introduit une dépendance CI bloquante.
