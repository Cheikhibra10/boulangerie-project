# Attributs qualité

Les exigences ci-dessous sont les priorités actuelles du système. Elles sont des objectifs d'exploitation ou de conception, pas des promesses automatiques.

| Priorité | Attribut | Exigence actuelle |
| --- | --- | --- |
| 1 | Intégrité | Les opérations financières et les mouvements de stock doivent éviter les écritures incohérentes |
| 2 | Sécurité | Les API protégées exigent un JWT valide ; les actions sont limitées par les rôles |
| 3 | Fiabilité | Flyway, les transactions ACID et les contrôles métier doivent rendre les opérations reproductibles |
| 4 | Maintenabilité | Les 12 modules restent sans cycle et leurs frontières sont vérifiées par des tests |
| 5 | Traçabilité | Les modifications sensibles sont auditées et les incidents sont journalisés |
| 6 | Exploitabilité | La santé, les migrations, les sauvegardes et les incidents disposent d'une procédure |

## Scénarios qualité

### QA-001 — Conflit de stock ou de caisse

- Source : deux utilisateurs modifiant simultanément une même ressource.
- Stimulus : mise à jour concurrente.
- Ressource : `StockProduit`, `StockIngredient`, `Caisse` ou `Periode`.
- Réponse : `HTTP 409`; l'écriture doit être rejetée sans écraser l'autre état.
- Mesure : tout conflit concurrent testé renvoie 409 et aucune écriture n'est perdue.

### QA-002 — Cohérence de l'écriture comptable

- Source : vente, versement livreur ou versement abonnement.
- Stimulus : paiement enregistré.
- Ressource : opération métier et mouvement de caisse.
- Réponse : la caisse est créée dans la même transaction ou toute l'opération est annulée.
- Mesure : 100 % des scénarios d'échec annulés n'ont ni vente ni mouvement partiel.

### QA-003 — Accès non autorisé

- Source : utilisateur authentifié ou requête anonyme.
- Stimulus : appel d'une action protégée.
- Ressource : endpoint REST ou topic WebSocket.
- Réponse : 401 sans identité valide, 403 sans rôle suffisant.
- Mesure : les suites de sécurité couvrent chaque privilège sensible.

### QA-004 — Évolution modulaire

- Source : développeur ajoutant une dépendance.
- Stimulus : modification introduisant une boucle entre modules.
- Ressource : graphe des imports Java.
- Réponse : le build échoue avant fusion.
- Mesure : `ModuleDependencyCycleTest` passe sur la branche finale.

### QA-005 — Récupération après incident

- Source : opérateur de production.
- Stimulus : migration ou service indisponible.
- Réponse : procédure de sauvegarde, restauration ou retour arrière vérifiable.
- Mesure : sauvegarde validée avant migration et restauration testée sur une base distincte.
