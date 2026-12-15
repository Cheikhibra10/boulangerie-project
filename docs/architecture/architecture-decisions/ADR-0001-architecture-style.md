# ADR-0001: Monolithe modulaire

- Status: Accepted
- Date: 2026-12-11
- Decision owner: Équipe produit / architecture
- Related requirements: O-01, O-02, O-04
- Related ADRs: ADR-0002

## 1. Context

La boulangerie doit gérer des processus fortement liés : une vente peut modifier la vente elle-même, la caisse, le stock et les données de reporting. Ces opérations doivent rester atomiques, faciles à diagnostiquer et simples à déployer.

Le projet est porté par une petite équipe, doit utiliser Java/Spring, PostgreSQL et une instance applicative unique. Il ne prévoit ni bus distribué, ni haute disponibilité multi-instance, ni équipes autonomes responsables de domaines distincts.

Le choix architectural doit donc préserver des transactions locales fiables tout en empêchant l'application de devenir un monolithe non maîtrisé.

### Scope

Cette décision couvre l'organisation du backend Spring Boot, les frontières entre les packages métier, les dépendances autorisées et le périmètre de déploiement initial.

Elle ne prescrit pas l'organisation interne détaillée de chaque module ni les outils de mise à l'échelle de l'infrastructure.

Elle ne décide pas non plus que tous les modules seront identiques : certains modules peuvent rester autonomes, tandis que `shared` fournit les mécanismes techniques communs. Elle fixe uniquement la règle qui doit préserver une cohérence globale : les domaines métier ne dépendent pas les uns des autres au hasard.

### Assumptions

- Les processus vente, stock, caisse, production et reporting évolueront ensemble suffisamment longtemps pour que le coût de transactions distribuées dépasserait leur bénéfice.
- Le périmètre opérationnel sera initialement servi par une seule instance. La décision ne suppose ni plusieurs copies de l'application ni une capacité de coordination entre instances.
- La petite équipe peut maintenir les frontières grâce à des tests exécutés dans le pipeline. Cette hypothèse devient fausse si les règles ne sont plus exécutées ou si les exceptions deviennent systématiques.
- Les dépendances entre packages restent explicables comme des relations métier. Une dépendance créée uniquement pour éviter une duplication locale doit être refusée ou reformulée.

### Constraints

- Java 21, Spring Boot 3.4.0 et Spring Modulith 1.4.4 sont les technologies retenues.
- PostgreSQL reste la base relationnelle unique.
- Aucun bus distribué, aucune haute disponibilité multi-instance et aucun stockage événementiel distribué ne sont requis dans le périmètre initial.
- Une dépendance directe vers une classe interne d'un autre module n'est pas une API valide.
- Les changements d'une transaction critique doivent pouvoir être validés ou annulés ensemble.

### Quality attributes

La décision privilégie, par ordre opérationnel : l'intégrité des opérations métier, la capacité à diagnostiquer un incident, la maintenabilité à long terme, la simplicité du déploiement et la vitesse d'évolution de l'équipe.

Le premier attribut est plus important que l'autonomie de déploiement dans le périmètre actuel. Par exemple, une vente ne doit pas enregistrer son paiement si l'écriture de caisse ou le mouvement de stock échoue. À l'inverse, l'application accepte temporairement que tous les modules soient redéployés ensemble.

### Non-goals

- Découper l'application en services indépendants avant d'avoir un besoin vérifié.
- Fournir une isolation réseau ou physique entre tous les domaines.
- Concevoir une capacité multi-instance dans ce document architectural.

### Decision statement

**Dans le contexte actuel, accepter le coût limité de modularité d'un monolithe plutôt que le coût permanent d'un système distribué.**

Cette formulation signifie concrètement : un seul artefact est déployé, une seule base contient les données transactionnelles, mais les packages métier doivent rester séparés par des contrats, des événements autorisés et des tests de dépendances. Le choix ne consiste donc pas à renoncer à la modularité ; il consiste à différer la séparation physique.

### Thesis

La thèse soutenue est la suivante : **une séparation logique forte est suffisante tant que la cohérence transactionnelle locale constitue une exigence centrale et que la séparation physique n'apporte pas encore un bénéfice démontré**.

Cette thèse n'affirme pas que les microservices sont intrinsèquement mauvais. Elle soutient qu'ils ne sont pas proportionnés aux contraintes actuelles : ils résoudraient principalement des problèmes d'autonomie de déploiement, d'isolation de charge et d'organisation d'équipes que le projet ne possède pas encore.

Une bonne preuve contre cette thèse serait une exigence indépendante démontrée dans au moins un domaine : charge qui ne peut plus être absorbée, déploiement autonome qui évite une interruption, équipe capable d'exploiter le domaine séparément ou exigence réglementaire imposant l'isolation. Une mauvaise preuve serait simplement « les microservices sont modernes » ou « ce domaine pourrait être plus indépendant plus tard ».

### Evidence and claim chain

- Les exigences FR-VEN-01 et O-02 demandent que le stock disponible, le paiement exact et le mouvement de caisse soient cohérents. Cette même opération engage plusieurs domaines mais peut être validée dans une seule transaction PostgreSQL.
- Le périmètre exclut explicitement le bus externe, la haute disponibilité multi-instance et les équipes métier autonomes. Ces éléments seraient nécessaires pour rendre une séparation réseau gouvernable, pas pour commencer le projet.
- Spring Modulith est déjà intégré à la stack déclarée. Les frontières peuvent donc être vérifiées par `BoulangerieModularityTest`, tandis que `ModuleDependencyCycleTest` détecte les cycles indépendamment de la version actuelle de l'API Spring Modulith.
- Les dépendances cycliques identifiées dans l'analyse du projet constituent une dette réelle. Elles montrent pourquoi les tests sont nécessaires ; elles ne montrent pas que le modèle logique doit être remplacé par des services distribués.

La chaîne probante est donc : besoins fortement liés -> cohérence locale importante -> monolithe modulaire préféré aux services distribués -> frontières vérifiables nécessaires -> révision lorsque les avantages d'une séparation physique deviennent mesurables.

### Architecture invariants

- Une opération inter-modules critique doit pouvoir rejoindre une même transaction PostgreSQL.
- Chaque module métier expose ses dépendances nécessaires à travers `api` ou des événements définis.
- Aucun cycle entre modules métier n'est acceptable.
- `shared` et `notifications` ne dépendent d'aucun module métier.
- Une nouvelle instance ou une communication réseau ne doit pas être introduite pour contourner une mauvaise frontière du code.

Lors d'une modification, ces invariants doivent être testés avant l'examen du besoin fonctionnel : une implémentation valide qui crée un cycle ou contourne l'API publique est réputée non conforme, même si ses tests métier passent.

## 2. Decision drivers

- Transactions ACID pour la vente, la caisse, le stock et la production.
- Simplicité de déploiement, d'exploitation et de diagnostic.
- Frontières explicites entre les domaines métier.
- Prévention des dépendances circulaires et des accès transversaux non maîtrisés.
- Charge limitée compatible avec une instance applicative unique.
- Adéquation avec une petite équipe sans expertise opérationnelle distribuée.

## 3. Options considered

L'évaluation ci-dessous privilégie les qualités nécessaires au périmètre actuel. « Fort » indique une bonne adéquation à l'unité temporelle initiale, et non une supériorité absolue à long terme.

| Critère | Microservices | Monolithe en couches | Monolithe modulaire |
| --- | --- | --- | --- |
| Cohérence transactionnelle | Faible : coordination distribuée | Forte : même processus et base | Forte : même processus et base |
| Séparation métier | Forte : services indépendants | Faible : découpage principalement technique | Forte : packages métier et contrats |
| Complexité opérationnelle initiale | Faible adéquation | Forte adéquation | Forte adéquation |
| Déploiement indépendant | Forte adéquation | Faible | Faible dans l'état actuel |
| Réversibilité | Faible : frontières distribuées déjà installées | Forte : simplicité, mais risque de refonte | Forte : extraction possible à partir de frontières vérifiées |
| Adéquation à l'équipe actuelle | Faible | Forte | Forte |

### Option A — Microservices

Benefits:
- Permet un déploiement, une autonomie d'équipe et une montée en charge indépendants par domaine.

Costs / risks:
- Introduit les transactions distribuées, la latence réseau, l'observabilité, les reprises après panne et un bus ou une infrastructure de coordination.
- Est disproportionné au regard de l'équipe, du périmètre et du besoin actuel de haute disponibilité.

### Option B — Monolithe en couches

Benefits:
- Offre le nombre minimal d'artefacts et la plus grande simplicité de démarrage.

Costs / risks:
- Sépare surtout les aspects techniques (`controller`, `service`, `repository`) au lieu des domaines métier.
- Autorise facilement les dépendances indirectes et rend l'évolution progressive vers des modules plus coûteuse.

### Option C — Monolithe modulaire

Benefits:
- Conserve les transactions ACID locales et un déploiement unique.
- Sépare explicitement les modules métier, leurs API publiques et leurs dépendances autorisées.
- Permet de vérifier les frontières automatiquement avec Spring Modulith.

Costs / risks:
- Limite la mise à l'échelle à l'ensemble de l'application.
- Déplace certains mécanismes distribués vers une discipline de modularité maintenue par les tests et les revues.

## 4. Decision

Construire une application Spring Boot unique découpée en modules Spring Modulith. Chaque package de premier niveau sous `com.boulangerie` représente un module métier ou transversal, avec un contrat public dans `api` lorsqu'une dépendance entre domaines est nécessaire.

Utiliser une seule base PostgreSQL pour conserver des transactions ACID entre les opérations de vente, stock, caisse et reporting. Ne pas introduire de bus de messages externe ni de stockage événementiel distribué dans l'état actuel.

## 5. Rationale

Le monolithe modulaire offre le meilleur compromis entre fiabilité transactionnelle, vitesse de livraison et séparation des responsabilités. Il respecte les contraintes O-01, O-02 et O-04 sans payer d'avance les coûts opérationnels des microservices.

Le code doit rester organisé autour des domaines métier, et non autour de couches techniques seules. Une architecture en couches peut être techniquement propre tout en laissant une vente connaître les détails internes de stock, caisse, administration ou reporting. Le monolithe modulaire impose au contraire que la dépendance ait une raison métier, un propriétaire et un contrat vérifiable.

Les API publiques Spring Modulith rendent les dépendances visibles ; les tests d'architecture empêchent leur dérive. Cela ne garantit pas à lui seul une bonne conception : un module peut appeler une API publique trop large ou partager des entités internes indirectement. Les revues doivent donc vérifier non seulement la direction des dépendances, mais aussi leur nombre, leur stabilité et leur cohérence métier.

Le choix n'est défendable que si les frontières restent réelles. L'option est donc associée à des tests automatiques, à des contrats explicites et à une dette connue ; elle ne consiste pas seulement à placer plusieurs packages dans une même application.

Le monolithe en couches a été écarté parce qu'il maximise la simplicité immédiate tout en minimisant les garanties contre le couplage. Les microservices ont été écartés parce que leurs avantages dépendent de capacités absentes du périmètre initial : équipes autonomes, indépendance de déploiement, isolation de charge et opérations distribuées.

### Anticipated objections

- **« Une séparation distribuée facilite l'évolution indépendante. »** Réponse : seule une équipe autonome, un besoin de versionnement distinct et une capacité opérationnelle réelle rendent cet avantage supérieur à son coût de cohérence.
- **« Le monolithe finira par devenir difficile à maintenir. »** Réponse : c'est un risque réel, mais il est contenu par les frontières vérifiées, les cycles interdits et les APIs explicites. Abandonner ces garde-fous rendrait toute architecture future incertaine.
- **« Spring Modulith constitue encore une dépendance à un framework. »** Réponse : la frontière reste exprimée par les packages, les API publiques et les tests ; une migration vers une autre technologie devrait commencer par préserver ces invariants.

## 6. Consequences

### Positive

- Une vente et les modifications connexes du stock ou de la caisse peuvent participer à une même transaction PostgreSQL.
- Le projet produit un seul artefact à construire, déployer et superviser.
- Les dépendances entre modules sont explicites, testées et documentables.
- Un domaine peut être extrait ultérieurement si ses besoins deviennent réellement indépendants.

### Negative / accepted trade-offs

- Toute modification de l'application redéploie l'ensemble des modules.
- Une charge maximale doit être absorbée par l'application entière ; les mécanismes distribués ne sont pas disponibles.
- Les frontières nécessitent une revue continue : le passage par `api` ne suffit pas si les modules deviennent fortement couplés.

### Risks and mitigations

- **Dérive de la modularité.** Si les règles ne sont exécutées que ponctuellement, de nouvelles dépendances peuvent devenir normales. Mitigation : exécuter les deux tests dans `mvn verify` et bloquer la fusion lorsqu'ils échouent.
- **Couplage excessif entre modules.** Une API publique peut masquer trop de détails ou être appelée dans un ordre incorrect. Mitigation : limiter les dépendances au package `api`, documenter les contrats, retirer les usages sans responsable métier et mesurer les dépendances lors des revues.
- **Limite de capacité de l'application unique.** Une croissance uniforme peut rendre toute la chaîne plus lente. Mitigation : établir une charge de référence, optimiser les requêtes et les index, puis utiliser la montée verticale avant d'admettre une séparation réseau.
- **Extraction prématurée d'un domaine.** Une extraction justifiée par une tendance future peut créer deux bases, deux déploiements et des transactions distribuées sans supprimer le besoin initial. Mitigation : exiger au moins une preuve indépendante parmi les conditions de révision.
- **Transaction longue ou dépendante d'un service externe.** Plus une transaction reste ouverte, plus elle augmente les verrouillages et les risques de reprise. Mitigation : conserver les opérations PostgreSQL critiques dans un périmètre court, puis isoler les appels HTTP, fichiers, notifications ou mécanismes externes du bloc transactionnel.

## 7. Validation

- Exécuter `BoulangerieModularityTest` à chaque intégration continue ; `modules.verify()` doit réussir.
- Exécuter `ModuleDependencyCycleTest` ; aucun cycle entre modules métier ni dépendance de `shared` ou `notifications` vers un module métier ne doit être détecté.
- Générer les diagrammes Modulith avec `BoulangerieDocumentationTest` et vérifier que les dépendances élevées ou transversales restent explicites.
- Tester les flux multi-modules avec les contrôles de transaction PostgreSQL : échec après une modification intermédiaire doit entraîner un rollback complet.
- Bloquer la fusion d'une modification qui ajoute une dépendance directe à un module interne ou contourne son contrat public `api`.
- Mesurer les performances et la charge avec une instance unique avant toute décision d'extraction ou de déploiement horizontal.

**Critères d'acceptation :** aucun échec architectural, aucune perte de données après rollback et aucune dépendance interdite. Les seuils de performance doivent être établis par le scénario métier réel avant le déploiement, puis conservés comme ligne de base.

**Preuve de validité :** les tests d'architecture et les transactions contrôlées doivent échouer lors d'une régression volontaire. L'absence d'échec sur une configuration perturbée invaliderait la confiance accordée à la fitness function.

## 8. Revisit conditions

Reconsidérer cette décision lorsqu'au moins l'un des critères suivants devient réel :

- Une mesure reproductible confirme qu'un domaine dépasse sa ligne de base de capacité ou dégrade les autres domaines malgré l'optimisation du code, des requêtes, des index et la montée verticale.
- Deux cycles de déploiement successifs montrent qu'un domaine doit être publié indépendamment pour respecter un objectif de disponibilité ou une cadence de release différente.
- Une équipe distincte assume la propriété opérationnelle bout en bout d'un domaine et dispose des moyens de supervision, de déploiement et de reprise des composants distribués.
- Une exigence vérifiée impose l'isolement physique ou géographique des données.
- Une preuve technique identifie un cas où une frontière distribuée apporte moins de risque ou moins de coût que la cohérence locale.

**Protocole de revue :** enregistrer les mesures sur au moins deux cycles représentatifs, documenter les optimisations déjà tentées, présenter les bénéfices indépendamment des coûts opérationnels, puis décider par écrit si la délimitation doit être conservée, affiner ou remplacée.
