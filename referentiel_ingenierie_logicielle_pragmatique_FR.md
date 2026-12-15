# Référentiel d'ingénierie logicielle pragmatique

## Guide pratique réutilisable pour concevoir, construire, tester et livrer des logiciels fiables

> **Objectif :** disposer d'une méthode concrète pour transformer un
> besoin métier parfois imprécis en une évolution logicielle utile,
> vérifiable, maintenable et exploitable en production.
>
> Ce document développe les principes pragmatiques sous forme de
> pratiques, d'exemples et de modèles opérationnels. Les exemples et
> modèles sont des adaptations pratiques ; ils ne constituent pas des
> modèles officiels d'un ouvrage particulier.

## Comment utiliser ce référentiel

Ce document est un guide de décision, pas un processus obligatoire à
appliquer intégralement à chaque tâche.

-   **Petite correction :** comprendre le comportement attendu,
    reproduire le problème, corriger, tester et relire le diff.
-   **Fonctionnalité :** rédiger un bref besoin, clarifier les règles,
    identifier les risques, construire une tranche fonctionnelle et
    vérifier les critères d'acceptation.
-   **Fonctionnalité critique :** ajouter une analyse de sécurité, des
    tests d'intégration et de concurrence, une stratégie de migration,
    de l'observabilité et un plan de récupération.

Avant d'appliquer une technique, demande-toi : 1. Quel problème concret
cette technique résout-elle ? 2. Quelle preuve montre que ce problème
existe ? 3. Quelle est l'application minimale qui apporte de la valeur ?
4. Quelle complexité supplémentaire introduit-elle ? 5. Comment vérifier
que le résultat est correct ?

Utilise `N/A` lorsqu'une section ne s'applique pas. Ne remplis pas tous
les modèles par automatisme.

### Organisation documentaire suggérée

``` text
docs/
  engineering/
    produit/
      briefs-fonctionnalites/
    decisions/
      ADR-0001-exemple.md
    qualite/
      strategie-de-tests.md
      definition-du-termine.md
    exploitation/
      runbooks/
      deploiement.md
    modeles/
      brief-fonctionnalite.md
      registre-risques.md
      rapport-anomalie.md
```

Conserve chaque information de référence à un seul endroit. Fais des
liens vers les documents existants plutôt que de dupliquer les mêmes
règles.

------------------------------------------------------------------------

# PARTIE I --- Comprendre avant de construire

# 1. Partir du problème, pas de la technologie

## 1.1 L'objectif de l'ingénierie

Une fonctionnalité n'est pas réussie simplement parce que le code
compile ou que l'API renvoie HTTP 200. Elle est réussie lorsqu'elle
résout le problème réel de ses utilisateurs dans les conditions réelles
d'exploitation.

Avant de choisir un framework, une base de données, un patron de
conception ou une structure de classes, clarifie :

| Question | Ce qu'il faut découvrir |
|---|---|
| Qui rencontre le problème ? | Utilisateur, rôle, équipe ou système externe |
| Que cherche-t-il à accomplir ? | Tâche réelle, pas seulement écran ou endpoint demandé |
| Comment cela fonctionne-t-il aujourd'hui ? | Processus existant, tâches manuelles, contournements |
| Quel résultat est attendu ? | Comportement observable |
| Quelles règles doivent toujours être respectées ? | Contraintes et invariants métier |
| Que peut-il se passer de travers ? | Données invalides, concurrence, panne, abus |
| Quelles sont les contraintes ? | Délais, budget, sécurité, performance, compétences |
| Comment mesurer le succès ? | Critères d'acceptation et indicateurs |

« Ajouter un endpoint de stock » décrit une solution technique possible,
pas encore le besoin métier.

## 1.2 Exemple concret : ventes et stock d'une boulangerie

**Demande initiale :**

> « Nous avons besoin d'une API pour vendre du pain et mettre à jour le
> stock. »

Questions à clarifier :

1.  Quels utilisateurs peuvent enregistrer une vente ?
2.  Quels produits peuvent être vendus ?
3.  La quantité est-elle exprimée en pièces, kilogrammes ou lots ?
4.  Le stock affiché correspond-il au stock réellement disponible ?
5.  Deux caissiers peuvent-ils vendre les dernières unités simultanément
    ?
6.  Que se passe-t-il si la vente est enregistrée mais que la mise à
    jour du stock échoue ?
7.  Une vente peut-elle être annulée ? Comment le stock est-il restauré
    ?
8.  Une vente est-elle autorisée lorsque la caisse est fermée ?
9.  Faut-il conserver une trace d'audit ?
10. Quel message le caissier doit-il recevoir lorsque le stock est
    insuffisant ?

**Formulation améliorée du besoin :**

> Un caissier autorisé doit pouvoir enregistrer la vente d'un produit
> actif. Le système vérifie que la quantité demandée est positive et
> disponible, enregistre la vente et diminue le stock de manière
> cohérente. Si l'opération échoue, le système ne doit pas conserver une
> vente sans son mouvement de stock correspondant, ni l'inverse. Le
> caissier reçoit un résultat explicite.

Cette formulation décrit le résultat et la contrainte de cohérence sans
imposer prématurément une architecture.

## 1.3 Distinguer objectif, exigence et implémentation

| Niveau | Exemple |
|---|---|
| Objectif métier | Les caissiers enregistrent leurs ventes de manière fiable |
| Exigence fonctionnelle | Un caissier peut vendre un produit disponible |
| Règle métier | Une vente ne peut pas consommer plus que le stock disponible |
| Exigence de qualité | Deux ventes simultanées ne doivent pas rendre le stock négatif |
| Implémentation possible | Transaction SQL et mise à jour conditionnelle du stock |

Ne confonds pas une idée d'implémentation avec une exigence confirmée.
Une transaction peut résoudre un problème d'atomicité, mais le
comportement attendu doit d'abord être défini.

## 1.4 Définir des critères d'acceptation mesurables

Critère faible : « La gestion du stock fonctionne. »

Critères vérifiables :

-   Étant donné un produit actif avec 20 unités disponibles, lorsqu'un
    caissier autorisé en vend 5, la vente est enregistrée et le stock
    disponible devient 15.
-   Étant donné 4 unités disponibles, lorsque le caissier en demande 5,
    l'opération est refusée et le stock reste à 4.
-   Lorsque deux demandes concurrentes tentent chacune de vendre les 3
    dernières unités, au maximum une demande réussit.
-   Si une erreur de persistance survient pendant l'opération, aucune
    partie de l'opération métier ne doit être validée.

Les critères décrivent des comportements observables, pas des noms de
méthodes ou des détails internes.

------------------------------------------------------------------------

# 2. Séparer les faits, les hypothèses, les décisions et les inconnues

Ces catégories ne doivent pas être mélangées.

| Catégorie | Signification | Exemple |
|---|---|---|
| Fait | Information vérifiée | Le stock du produit est conservé en base |
| Hypothèse | Information plausible mais non vérifiée | Un seul caissier utilise une caisse à la fois |
| Inconnue | Information à découvrir | Deux caissiers peuvent-ils vendre simultanément ? |
| Décision | Choix assumé | La base doit empêcher un stock négatif |
| Contrainte | Condition imposée | La première version doit sortir dans six semaines |

## 2.1 Associer une méthode de vérification à chaque hypothèse

| Hypothèse | Impact si elle est fausse | Vérification |
|---|---|---|
| Un seul caissier utilise la caisse | Risque de concurrence sur le stock | Observer le fonctionnement réel |
| Les identifiants produits sont stables | Mauvaise association lors des imports | Examiner la politique d'identification |
| Le prestataire de paiement est disponible | Échec du paiement | Examiner le SLA et tester le bac à sable |
| Les rapports utilisent l'heure de Dakar | Mauvaise classification des opérations autour de minuit | Confirmer la convention comptable |

Une hypothèse sans méthode de vérification devient un risque caché.

## 2.2 Prioriser les inconnues selon leur impact

Évalue qualitativement : - **Impact :** faible, moyen ou élevé. -
**Incertitude :** faible, moyenne ou élevée. - **Priorité :** traiter
d'abord les inconnues à fort impact et forte incertitude.

N'investis pas deux jours dans un détail visuel alors qu'une question
non résolue sur la cohérence des paiements peut invalider la conception.

### Modèle réutilisable : journal des hypothèses et décisions

``` markdown
# Journal — [Projet ou fonctionnalité]

| ID | Type | Énoncé | Impact si faux | Preuve / vérification | Responsable | Statut |
|---|---|---|---|---|---|---|
| A-01 | Hypothèse | | | | | À vérifier |
| U-01 | Inconnue | | | | | En investigation |
| D-01 | Décision | | | | | Acceptée |

## Condition de réexamen
Quelle nouvelle information pourrait remettre ce point en question ?
```

Une hypothèse n'est pas confirmée parce que l'équipe est d'accord. Elle
l'est lorsque des éléments concrets la soutiennent.

------------------------------------------------------------------------

# 3. Choisir la bonne technique d'ingénierie

Un prototype, une tranche fonctionnelle, un test, une revue de
conception et une implémentation de production ne répondent pas au même
besoin.

| Situation | Technique adaptée | Résultat attendu |
|---|---|---|
| Comportement d'une API externe inconnu | Spike / prototype | Comprendre l'authentification, les limites, les erreurs et le format |
| Performance SQL incertaine | Benchmark / plan d'exécution | Mesures sur des données représentatives |
| Intégration de bout en bout incertaine | Tranche fonctionnelle / tracer bullet | Un parcours réel qui traverse le système |
| Règle métier floue | Clarification et exemples | Règle explicite et critères d'acceptation |
| Calcul complexe | Table de décision et tests | Comportement vérifié |
| Opération sensible | Analyse de menaces et tests de sécurité | Menaces et contrôles identifiés |
| Risque de concurrence | Test d'intégration concurrent | Preuve du comportement sous contention |
| Bug existant | Reproduction et test de non-régression | Échec reproductible puis correction vérifiée |

## 3.1 Spike : apprendre avant de s'engager

Un spike est une investigation limitée dans le temps qui répond à une
question précise. Le code produit peut être jetable.

**Exemple :**

> L'API du prestataire de mobile money fournit-elle un callback fiable
> de statut de paiement et comment l'authentifier ?

Un bon spike : 1. Formule la question. 2. Identifie la décision qui
dépend de la réponse. 3. Définit l'expérience minimale. 4. Fixe une
limite de temps. 5. Consigne les observations, pas seulement la
conclusion. 6. Précise la décision et les incertitudes restantes. 7.
Supprime le prototype ou réécrit proprement le code de production.

Un spike ne justifie pas de conserver du code expérimental en
production.

### Modèle de spike

``` markdown
# Spike — [Question]

## Décision à éclairer
-

## Inconnue
-

## Pourquoi est-ce important ?
-

## Hypothèse
-

## Expérience minimale
-

## Limite de temps
-

## Éléments observés
- Requête / configuration :
- Réponse :
- Comportement en erreur :
- Mesures :

## Conclusion
- [ ] Confirmée
- [ ] Rejetée
- [ ] Non concluante

## Décision et conséquences
-

## Risques restants
-

## Sort du prototype
- [ ] Supprimer
- [ ] Réimplémenter proprement
- [ ] Conserver un composant après revue
```

## 3.2 Tracer bullet : prouver le vrai parcours d'intégration

Une tracer bullet est une implémentation fine mais fonctionnelle qui
traverse les frontières importantes du système. Elle est destinée à
évoluer.

**Exemple :** enregistrer une vente depuis le client web, en passant par
l'API réelle, l'autorisation, le service applicatif, la transaction
PostgreSQL et la réponse.

Elle révèle tôt : - Une configuration d'authentification incorrecte. -
Un schéma de base inadapté. - Un contrat API incompatible avec le
frontend. - Une mauvaise frontière transactionnelle. - Une configuration
de déploiement incomplète. - Des journaux insuffisants pour
diagnostiquer les erreurs.

Construis d'abord le plus petit parcours représentatif. Élargis ensuite.

## 3.3 Prototype ou tracer bullet ?

| Dimension | Spike / prototype | Tranche fonctionnelle |
|---|---|---|
| Objectif | Réduire une inconnue | Prouver un parcours complet |
| Durée de vie | Souvent jetable | Destinée à évoluer |
| Périmètre | Expérience ciblée | Fonctionnalité fine mais intégrée |
| Qualité | Suffisante pour apprendre | Fondations orientées production |
| Livrable | Preuve et décision | Parcours fonctionnel |

------------------------------------------------------------------------

# 4. Découper le travail et estimer honnêtement

## 4.1 Découper par résultat et dépendance

Une tâche doit être assez petite pour que son objectif, sa réalisation
et sa vérification soient compréhensibles.

Tâche trop vague : « Implémenter les ventes ».

Découpage plus utile :

1.  Clarifier les règles de vente et d'annulation.
2.  Définir le contrat de requête et de réponse.
3.  Protéger la disponibilité du stock.
4.  Enregistrer la vente et le mouvement de stock de manière atomique.
5.  Ajouter l'autorisation.
6.  Ajouter les tests unitaires et d'intégration.
7.  Définir les erreurs et les journaux.
8.  Vérifier le parcours depuis l'interface web.
9.  Relire le code et préparer le déploiement.

Évite de découper uniquement par couches techniques si cela repousse
toute intégration à la fin.

## 4.2 Estimation à trois points

-   **O :** durée optimiste.
-   **M :** durée la plus probable.
-   **P :** durée pessimiste, en tenant compte des difficultés
    plausibles.

Estimation pondérée courante :

\[ E = `\frac{O + 4M + P}{6}`{=tex} \]

Exemple : - O = 2 heures - M = 4 heures - P = 10 heures

\[ E = `\frac{2 + 4(4) + 10}{6}`{=tex} `\approx 4`{=tex},67
`\text{ heures}`{=tex} \]

C'est une aide à la planification, pas une promesse ni une garantie
statistique.

## 4.3 Estimer aussi l'incertitude

Inclure : - Clarification des besoins. - Découverte d'une API ou
bibliothèque inconnue. - Migrations et correction des données. -
Intégration entre modules. - Préparation des données et environnements
de test. - Revue et corrections. - Déploiement et vérification. -
Documentation et transmission.

### Modèle de plan de travail

``` markdown
# Plan — [Fonctionnalité]

| ID | Livrable | Dépendance | O | M | P | Vérification |
|---|---|---|---:|---:|---:|---|
| T1 | Clarifier les règles | — | | | | Exemples validés |
| T2 | Définir contrat et domaine | T1 | | | | Revue |
| T3 | Implémenter le comportement | T2 | | | | Tests unitaires |
| T4 | Intégrer la persistance | T3 | | | | Tests d'intégration |
| T5 | Intégrer l'appelant / UI | T3-T4 | | | | Test d'acceptation |
| T6 | Vérifier sécurité et erreurs | T4-T5 | | | | Tests ciblés |
| T7 | Revue et livraison | T6 | | | | Checklist |

## Hypothèses d'estimation
-

## Incertitudes principales
-

## Dépendances / blocages
-

## Condition de réestimation
Quelle nouvelle information modifierait l'estimation ?
```

------------------------------------------------------------------------

# PARTIE II --- Concevoir pour le changement sans sur-ingénierie

# 5. Garder une solution aussi simple que le problème le permet

La simplicité ne consiste pas à ignorer la complexité. Elle consiste à
ne pas en ajouter sans bénéfice réel.

## 5.1 Commencer par la conception adéquate la plus simple

Avant d'ajouter une abstraction, demande-toi :

1.  Existe-t-il réellement plusieurs variantes aujourd'hui ?
2.  Une même connaissance métier est-elle dupliquée ?
3.  L'abstraction clarifie-t-elle le domaine ?
4.  Réduit-elle le couplage ou le déplace-t-elle seulement ?
5.  Un nouveau développeur peut-il la comprendre rapidement ?
6.  Son coût est-il justifié par un besoin ou un risque démontré ?

Ne crée pas automatiquement une interface pour chaque classe. N'ajoute
pas une factory, une stratégie, un bus d'événements ou un framework
générique uniquement parce que le patron existe.

## 5.2 Exemple : éviter une abstraction spéculative

Un système ne prend actuellement en charge qu'un seul prestataire de
paiement.

Une architecture potentiellement excessive :

``` java
interface PaymentStrategy {
    PaymentResult pay(PaymentCommand command);
}

interface PaymentStrategyFactory {
    PaymentStrategy getStrategy(PaymentMethod method);
}

interface PaymentOrchestrator {
    PaymentResult execute(PaymentCommand command);
}
```

Si une seule implémentation stable existe et qu'aucune variation
significative n'est prévue, ces couches peuvent ajouter de la navigation
sans résoudre un problème actuel.

Un point de départ plus simple :

``` java
@Service
public class PaymentService {
    private final PaymentGateway paymentGateway;

    public PaymentService(PaymentGateway paymentGateway) {
        this.paymentGateway = paymentGateway;
    }

    public PaymentResult pay(PaymentCommand command) {
        return paymentGateway.pay(command);
    }
}
```

Une interface à la frontière d'un système externe peut être justifiée
parce que ce système est une dépendance volatile et doit pouvoir être
remplacé ou simulé en test. Le principe n'est pas « éviter les
interfaces », mais « créer les frontières qui protègent une
responsabilité réelle ».

## 5.3 DRY : éliminer la duplication de connaissance

DRY signifie *Don't Repeat Yourself* : une règle métier ou une
connaissance doit avoir une représentation faisant autorité.

Cela ne signifie pas que chaque ligne ressemblante doit devenir une
abstraction partagée.

Règle dupliquée :

``` java
if (product.getStatus() == ACTIVE && product.getStock() > 0) {
    // ...
}
```

Si la définition d'un produit vendable change, plusieurs copies peuvent
diverger.

Une méthode métier peut exprimer la règle :

``` java
public boolean isSellable() {
    return status == ProductStatus.ACTIVE
        && availableQuantity.isPositive();
}
```

Partage la logique lorsque sa signification est réellement identique.
Deux calculs similaires en apparence peuvent représenter deux règles
métier différentes.

## 5.4 Orthogonalité : limiter le rayon d'impact

Des composants sont plus orthogonaux lorsque les changements dans un
domaine n'imposent pas des modifications sans rapport ailleurs.

Exemples : - Modifier la mise en forme PDF ne doit pas modifier le
calcul du stock. - Changer de prestataire de paiement ne doit pas
réécrire les règles de vente. - Changer l'interface ne doit pas
redéfinir les invariants métier. - Changer la présentation d'un rapport
ne doit pas modifier les faits comptables persistés.

Pratiques utiles : - Donner une responsabilité claire à chaque module. -
Garder la logique métier indépendante du format HTTP. - Utiliser des
contrats explicites aux frontières. - Éviter l'état mutable partagé. -
Garder les dépendances compréhensibles. - Tester les frontières, pas
uniquement les classes isolées.

## 5.5 Réversibilité et décisions coûteuses

Certaines décisions sont faciles à modifier, d'autres créent des
engagements durables.

| Décision | Réversibilité habituelle |
|---|---|
| Libellé d'un bouton | Élevée |
| Nom d'une méthode interne | Élevée |
| Contrat API utilisé par plusieurs clients | Moyenne |
| Stratégie d'identité et de migration des données | Moyenne à faible |
| Contrat d'un prestataire de paiement | Moyenne |
| Propriété des données entre modules | Faible |
| Schéma d'événement public consommé par plusieurs systèmes | Faible |

Pour les décisions coûteuses, consigne les options, les conséquences et
les chemins de migration. Ne rédige pas un ADR pour chaque détail
trivial.

------------------------------------------------------------------------

# 6. Utiliser le langage métier et des contrats explicites

## 6.1 Faire exprimer le métier par le code

Noms vagues :

``` java
process(data);
update(value);
handleOperation(request);
```

Noms plus précis :

``` java
recordSale(command);
decreaseAvailableStock(productId, quantity);
calculateMonthlySubscriptionBalance(subscriptionId, period);
```

Utilise les termes compris par les personnes qui exploitent le métier.
Si un terme est ambigu, définis-le dans un glossaire.

## 6.2 Distinguer validation technique et protection métier

La validation intervient à plusieurs niveaux, avec des responsabilités
différentes.

| Frontière | Responsabilité | Exemple |
|---|---|---|
| Requête HTTP | Vérifier la forme et les contraintes élémentaires | Identifiant requis, quantité positive |
| Cas d'usage applicatif | Coordonner droits et processus | Le caissier peut enregistrer une vente |
| Modèle métier | Protéger les invariants | La vente ne consomme pas un stock indisponible |
| Base de données | Protéger l'intégrité persistée et la concurrence | Clés étrangères, unicité, mise à jour conditionnelle |
| Intégration externe | Vérifier les données non fiables | Signature d'un callback de paiement |

Une annotation de validation sur un DTO ne remplace pas une règle
métier. Celle-ci doit rester vraie si l'opération est appelée depuis un
autre endpoint, une tâche planifiée, un consommateur de message ou un
test.

## 6.3 Contrats : préconditions, postconditions et invariants

-   **Précondition :** ce qui doit être vrai avant l'opération.
-   **Postcondition :** ce qui doit être vrai après une réussite.
-   **Invariant :** ce qui doit rester vrai dans tous les états valides.

Exemple : vente d'un produit.

**Préconditions** - Le produit existe. - Le produit est vendable. - La
quantité demandée est positive. - L'acteur est autorisé. - Le stock est
suffisant.

**Postconditions après réussite** - Une vente existe. - Le mouvement de
stock correspondant existe. - Le stock disponible est diminué exactement
de la quantité vendue. - La vente et le mouvement sont validés de
manière cohérente.

**Invariant** - Le stock disponible ne doit jamais être négatif.

## 6.4 Exemple d'implémentation : protéger le stock en base

Une implémentation naïve peut être incorrecte en concurrence :

``` java
Product product = repository.findById(productId).orElseThrow();

if (product.getStock().compareTo(quantity) < 0) {
    throw new InsufficientStockException();
}

product.decreaseStock(quantity);
repository.save(product);
```

Deux transactions peuvent lire le même stock avant que l'une d'elles
n'écrive. Chacune peut croire que la quantité est disponible.

Une mise à jour conditionnelle en base constitue une solution possible :

``` sql
UPDATE product
SET available_quantity = available_quantity - :quantity
WHERE id = :productId
  AND status = 'ACTIVE'
  AND available_quantity >= :quantity;
```

Interprétation du nombre de lignes modifiées : - `1` : la diminution a
réussi. - `0` : produit absent, inactif ou stock insuffisant ;
distinguer ces cas si l'API doit fournir un message précis.

Cette requête doit être exécutée dans la même transaction que
l'enregistrement de la vente et du mouvement de stock.

Exemple Spring :

``` java
@Service
@RequiredArgsConstructor
public class SaleService {

    private final ProductStockRepository stockRepository;
    private final SaleRepository saleRepository;
    private final StockMovementRepository movementRepository;

    @Transactional
    public SaleResult recordSale(RecordSaleCommand command) {
        validatePositiveQuantity(command.quantity());

        int updated = stockRepository.decreaseIfAvailable(
            command.productId(),
            command.quantity()
        );

        if (updated != 1) {
            throw new InsufficientStockException(command.productId());
        }

        Sale sale = saleRepository.save(
            Sale.create(command.productId(), command.quantity())
        );

        movementRepository.save(
            StockMovement.sale(
                sale.getId(),
                command.productId(),
                command.quantity()
            )
        );

        return SaleResult.from(sale);
    }
}
```

Cet exemple est illustratif. Une vraie implémentation doit définir la
précision monétaire, la compatibilité des unités, l'identité du
caissier, le prix historique, l'annulation, l'idempotence, l'audit et
les erreurs.

**Attention :** `@Transactional` ne garantit l'atomicité attendue que si
les écritures concernées utilisent le même gestionnaire de transactions
et la même transaction de base. Cela ne rend pas un appel à une API de
paiement externe atomique avec PostgreSQL.

## 6.5 Les contraintes de base de données font partie de la correction

Utilise des contraintes pour protéger les faits qui doivent rester vrais
même si le code applicatif contient un bug.

``` sql
ALTER TABLE sale
    ADD CONSTRAINT ck_sale_quantity_positive
    CHECK (quantity > 0);

ALTER TABLE stock_movement
    ADD CONSTRAINT ck_stock_movement_quantity_positive
    CHECK (quantity > 0);

ALTER TABLE subscription_line
    ADD CONSTRAINT uq_subscription_line_period_client
    UNIQUE (subscription_id, client_id);
```

La dernière contrainte n'est correcte que si la règle métier autorise
réellement au plus une ligne pour ce couple abonnement/client. Une
contrainte doit traduire une règle confirmée, pas une supposition.

------------------------------------------------------------------------

# 7. Rendre les échecs explicites

## 7.1 Identifier les catégories d'échec

| Échec | Exemple | Réponse attendue |
|---|---|---|
| Entrée invalide | Quantité négative | Refuser à la frontière |
| Refus métier | Stock insuffisant | Retourner une erreur métier claire |
| Ressource absente | Identifiant produit inconnu | Résultat de type introuvable |
| Autorisation refusée | Rôle insuffisant | Refuser et auditer si nécessaire |
| Conflit de concurrence | Stock modifié entre-temps | Refuser ou réessayer selon la politique |
| Infrastructure | Base indisponible | Échouer sans annoncer une réussite |
| Dépendance externe | Timeout du prestataire | Préserver un état réconciliable |
| Défaut inattendu | NullPointerException | Journaliser le contexte et préserver la cause |

## 7.2 Échouer clairement, ne pas masquer les erreurs

À éviter :

``` java
try {
    paymentGateway.pay(command);
} catch (Exception ignored) {
    return PaymentResult.success();
}
```

Ce code annonce une réussite alors que le paiement peut avoir échoué.

Préférer une traduction explicite à la frontière :

``` java
try {
    return paymentGateway.pay(command);
} catch (PaymentProviderTimeoutException exception) {
    throw new PaymentPendingException(
        "Le statut du paiement n'a pas pu être confirmé",
        exception
    );
}
```

N'intercepte pas des exceptions générales si la couche ne peut pas
prendre une décision utile. Préserve la cause originale. N'expose pas de
stack trace ni de données sensibles du prestataire au client.

## 7.3 Concevoir des erreurs utiles aux utilisateurs et aux opérateurs

Une erreur API utile peut contenir : - Un code stable et exploitable par
machine. - Un message compréhensible et sûr. - Un identifiant de
corrélation ou de trace. - Les erreurs de champs, si nécessaire. - Aucun
secret, jeton ou identifiant de paiement sensible.

Exemple :

``` json
{
  "code": "INSUFFICIENT_STOCK",
  "message": "La quantité demandée n'est pas disponible.",
  "traceId": "7f2d..."
}
```

Le format doit être cohérent dans toute l'API.

------------------------------------------------------------------------

# PARTIE III --- Construire, intégrer et vérifier

# 8. Construire des tranches fonctionnelles et intégrer tôt

## 8.1 Pourquoi les tranches fonctionnelles sont importantes

Une tranche fonctionnelle livre un comportement complet mais limité à
travers le système.

Pour une application web, elle peut traverser : 1. Navigateur ou client
API. 2. Authentification et autorisation. 3. Lecture et validation de la
requête. 4. Cas d'usage applicatif. 5. Comportement métier. 6.
Persistance ou intégration externe. 7. Construction de la réponse. 8.
Journaux et gestion des erreurs. 9. Vérification automatisée.

Évite de construire tous les contrôleurs, puis tous les services, puis
tous les repositories, avant de tout intégrer à la fin. Les problèmes de
contrat et d'environnement apparaîtraient trop tard.

## 8.2 Exemple : première tranche de vente

**Périmètre :** vendre un produit actif existant avec paiement en
espèces. Ne commence pas par les remises, remboursements, mobile money,
livraisons et rapports complexes.

**Preuves de complétion** - Un caissier autorisé peut soumettre la
vente. - Une quantité invalide est refusée. - Un stock insuffisant est
refusé. - Une vente réussie diminue le stock. - Vente et mouvement de
stock sont persistés de manière cohérente. - L'API retourne la référence
de la vente. - Un test d'intégration exerce la transaction avec la
base. - Les journaux identifient l'opération sans exposer de données
sensibles.

Après validation de cette tranche, ajoute les autres moyens de paiement
et parcours.

### Modèle de tranche fonctionnelle

``` markdown
# Tranche fonctionnelle — [Cas d'usage]

## Résultat utilisateur
-

## Scénario complet minimal
-

## Parcours
- [ ] Client / interface
- [ ] Authentification
- [ ] Autorisation
- [ ] Validation de la requête
- [ ] Cas d'usage applicatif
- [ ] Règles métier
- [ ] Persistance / système externe
- [ ] Réponse
- [ ] Journaux et métriques
- [ ] Test automatisé

## Scénario d'échec
-

## Preuve de fonctionnement
-

## Limites connues
-

## Prochaine évolution
-
```

------------------------------------------------------------------------

# 9. Tester le comportement, pas les détails internes

Les tests apportent des preuves sur des comportements définis dans des
conditions définies. Une suite verte ne prouve pas l'absence de défauts,
mais une bonne suite réduit l'incertitude et protège contre les
régressions.

## 9.1 Choisir le bon niveau de test

| Niveau | Objectif | Exemple |
|---|---|---|
| Unitaire | Vérifier une logique isolée | Calcul de quantité et de prix |
| Intégration | Vérifier la collaboration avec l'infrastructure | Requête repository sur PostgreSQL |
| API / composant | Vérifier une frontière applicative | Autorisation et réponse HTTP |
| Acceptation / bout en bout | Vérifier un parcours utilisateur | Le caissier enregistre une vente |
| Contrat | Vérifier la compatibilité entre systèmes | Payload d'un callback de paiement |
| Architecture | Vérifier les règles structurelles | Dépendances interdites entre modules |
| Performance | Vérifier le comportement sous charge | Latence d'une requête sur données réalistes |
| Sécurité | Vérifier les propriétés de sécurité | Un utilisateur non autorisé ne vend pas |

N'utilise pas un test de bout en bout pour chaque calcul. Ne simule pas
la base dans un test dont l'objectif est de vérifier une contrainte SQL
ou une transaction réelle.

## 9.2 Déduire les tests des règles et frontières

Pour une quantité : - Quantité positive normale. - Zéro. - Valeur
négative. - Quantité exactement égale au stock. - Une unité au-dessus du
stock. - Valeur très grande. - Mauvaise unité, si les unités existent.

Pour l'argent : - Précision décimale. - Règle d'arrondi. - Devise. -
Montants nuls et négatifs. - Montant maximal autorisé. - Totaux de
plusieurs lignes.

Pour les dates : - Limites de début et de fin. - Passage d'un mois à
l'autre. - Conversion de fuseau horaire. - Heure d'été si pertinente. -
Événements reçus en retard, si applicable.

## 9.3 Matrice de tests : vente et stock

Supposons un produit avec 10 pièces disponibles.

| ID | Stock initial | Quantité demandée | Résultat attendu | Stock final |
|---|---:|---|---|---:|
| S1 | 10 | 3 | Réussite | 7 |
| S2 | 10 | 10 | Réussite si l'épuisement exact est autorisé | 0 |
| S3 | 10 | 11 | Stock insuffisant | 10 |
| S4 | 10 | 0 | Quantité invalide | 10 |
| S5 | 10 | -1 | Quantité invalide | 10 |
| S6 | 0 | 1 | Stock insuffisant | 0 |
| S7 | 10 | 3, puis erreur de base pendant l'enregistrement | Transaction annulée | 10 |
| S8 | 3 | Deux ventes concurrentes de 3 | Une seule au maximum réussit | 0 |

S8 exige un test d'intégration tenant compte de la concurrence. Un test
unitaire de `isAvailable()` ne prouve pas la sécurité concurrente de
PostgreSQL.

## 9.4 Tester le contrat observable

Un test faible vérifie qu'une méthode privée a été appelée. Un test plus
fort vérifie le comportement important :

``` java
@Test
void shouldRejectSaleWhenStockIsInsufficient() {
    // Given
    givenProductWithStock(4);

    // When / Then
    assertThatThrownBy(() ->
        saleService.recordSale(commandForQuantity(5))
    ).isInstanceOf(InsufficientStockException.class);

    assertThat(productStock()).isEqualTo(4);
    assertThat(numberOfSales()).isZero();
}
```

Exemple illustratif : adapte la préparation aux bibliothèques et à la
stratégie de persistance du projet.

## 9.5 Tests de non-régression

Lorsqu'un défaut est corrigé : 1. Reproduire le problème. 2. Écrire un
test qui échoue avec le comportement défectueux. 3. Corriger la cause.
4. Vérifier que le test passe. 5. Exécuter les tests voisins. 6.
Conserver le test pour éviter le retour du défaut.

Une correction sans test de non-régression peut résoudre l'incident du
jour sans protéger la prochaine livraison.

------------------------------------------------------------------------

# 10. Rendre explicites la concurrence et les transactions

Les bugs de concurrence sont souvent invisibles lors des tests manuels
ordinaires.

## 10.1 Identifier les opérations simultanées possibles

Exemples : - Deux caissiers vendent les dernières unités. - Deux
requêtes paient la même facture. - Un utilisateur soumet deux fois le
même formulaire. - Un message est livré plusieurs fois. - Une tâche
planifiée chevauche une opération manuelle. - Deux administrateurs
modifient le même enregistrement.

## 10.2 Choisir une stratégie de concurrence consciemment

| Stratégie | Cas d'utilisation | Compromis |
|---|---|---|
| Verrouillage optimiste | Conflits relativement rares | Le client doit gérer le conflit de version |
| Verrouillage pessimiste | Sérialiser l'accès à des lignes critiques | Contention et interblocages |
| Mise à jour SQL conditionnelle | Invariant exprimable dans une instruction | Interpréter le nombre de lignes modifiées |
| Contrainte unique | Un état dupliqué doit être impossible | Traduire le conflit |
| Clé d'idempotence | Les retries peuvent répéter une commande | Stockage et durée de vie de la clé |
| File / traitement séquencé | Les opérations doivent être ordonnées | Infrastructure et exploitation supplémentaires |

N'ajoute pas de verrou distribué ou de broker avant d'avoir démontré
qu'un mécanisme plus simple en base ne suffit pas.

## 10.3 Idempotence : protéger contre les commandes répétées

Un client peut réessayer après un timeout alors que le serveur a déjà
terminé la première opération.

Pour une opération comme l'initiation d'un paiement, une clé
d'idempotence peut éviter une double exécution.

Flux conceptuel : 1. Le client envoie une commande avec une clé unique.
2. Le serveur enregistre la clé et l'identité de la requête. 3. Si la
même clé et la même requête reviennent, le serveur retourne le résultat
initial. 4. Si la même clé est réutilisée avec une requête différente,
il refuse. 5. La durée de conservation et la gestion des opérations en
cours sont définies.

L'idempotence ne signifie pas simplement « ignorer les doublons ». C'est
un contrat de répétition sûre.

## 10.4 Systèmes externes et frontières transactionnelles

Une transaction PostgreSQL ne peut généralement pas annuler un débit
déjà effectué par un prestataire de paiement.

Un workflow de paiement peut nécessiter des états explicites :

``` text
CREATED -> PENDING -> CONFIRMED
                   -> FAILED
                   -> UNKNOWN / RECONCILIATION_REQUIRED
```

Le modèle exact doit correspondre au comportement du prestataire et aux
règles métier.

Si le prestataire expire, ne suppose pas que le paiement a échoué. Il
peut avoir été traité alors que la réponse a été perdue. Consulte son
statut ou effectue une réconciliation à partir d'une référence stable
avant de lancer un nouveau débit.

Pour des workflows distribués à plusieurs étapes, un saga ou un outbox
peut être justifié. Ces patrons ajoutent de la complexité opérationnelle
: utilise-les lorsque le problème de cohérence le nécessite.

------------------------------------------------------------------------

# 11. Déboguer méthodiquement

## 11.1 Boucle de débogage

1.  Décrire précisément le symptôme.
2.  Le reproduire avec des entrées connues.
3.  Capturer l'erreur et les journaux pertinents.
4.  Identifier la première couche où le comportement réel diverge du
    comportement attendu.
5.  Examiner les entrées, l'état, la configuration et les dépendances à
    cette frontière.
6.  Formuler une hypothèse réfutable.
7.  Lancer une expérience qui peut la confirmer ou l'infirmer.
8.  Identifier la cause racine.
9.  Appliquer la correction minimale correcte.
10. Ajouter un test de non-régression.
11. Vérifier les comportements voisins et communiquer le résultat.

Évite le débogage à l'aveugle : modifier plusieurs éléments sans rapport
en même temps rend la relation de cause à effet impossible à établir.

## 11.2 Exemple : connexion PostgreSQL refusée

**Symptôme :** Spring Boot échoue avec une erreur de connexion
PostgreSQL refusée.

Ne change pas immédiatement le mot de passe. Un refus de connexion
indique généralement que l'hôte ou le port ciblé n'accepte pas la
connexion ; c'est différent d'un rejet d'authentification.

| Couche | Question | Preuve |
|---|---|---|
| Configuration | Quelle URL JDBC est réellement active ? | Configuration de démarrage, secrets masqués |
| Environnement | L'application tourne-t-elle sur l'hôte ou dans un conteneur ? | Contexte du processus |
| Hôte | Que signifie `localhost` depuis cet environnement ? | Topologie réseau |
| Port | PostgreSQL écoute-t-il sur le port attendu ? | Mapping de ports |
| Service | La base est-elle saine ? | Journaux et health check |
| Réseau | Le runtime de l'application atteint-il la base ? | Test depuis le même réseau |
| Identifiants | Le serveur rejette-t-il l'authentification ? | Erreur PostgreSQL correspondante |

**Distinction importante avec Docker :**

Dans un conteneur, `localhost` désigne ce conteneur, pas l'hôte ni un
autre conteneur. Dans un réseau Docker Compose, l'hôte de la base est
généralement le nom du service, par exemple :

``` properties
spring.datasource.url=jdbc:postgresql://db:5432/boulangerie
```

Cet exemple est valable uniquement si le service Compose s'appelle
réellement `db` et que les conteneurs partagent le réseau correspondant.

Consigne : - Le contexte d'exécution exact. - La configuration effective
sans secrets. - La première frontière réseau défaillante. - La preuve de
la cause. - La correction. - Une vérification qui évite la réapparition.

### Modèle de rapport d'anomalie

``` markdown
# Anomalie — [Symptôme précis]

## Impact
Qui est affecté ? Des données sont-elles en danger ?

## Comportement attendu
-

## Comportement observé
-

## Étapes de reproduction
1.
2.
3.

## Entrées et état
-

## Environnement
- Version / commit :
- Runtime :
- Base de données :
- Configuration utile (secrets masqués) :

## Journaux / erreur
-

## Première frontière incorrecte
-

## Hypothèse
-

## Expérience et preuve
-

## Cause racine
-

## Correction
-

## Test de non-régression
-

## Déploiement / récupération des données
-
```

------------------------------------------------------------------------

# PARTIE IV --- Qualité, sécurité et exploitabilité

# 12. Considérer la qualité comme un ensemble de preuves répétables

La qualité n'est ni une impression ni une simple approbation de revue.
Elle s'appuie sur des vérifications reproductibles.

Une stratégie réaliste peut inclure : - Tests unitaires. - Tests
d'intégration. - Tests d'acceptation. - Analyse statique. - Analyse des
dépendances et vulnérabilités. - Tests d'architecture. - Validation des
migrations. - Contrôles CI/CD. - Tests de performance des parcours
critiques. - Tests exploratoires manuels lorsque l'automatisation n'est
pas rentable.

## 12.1 Exemple de pipeline CI

``` text
Commit / Pull Request
        |
        v
Compilation et formatage
        |
        v
Tests unitaires
        |
        v
Analyse statique
        |
        v
Tests d'intégration (base comprise)
        |
        v
Contrôles de sécurité / dépendances
        |
        v
Construction de l'artefact
        |
        v
Déploiement en staging
        |
        v
Tests smoke / acceptation
        |
        v
Validation et déploiement production
```

Le pipeline dépend du risque et du contexte. Ne bloque pas un petit
projet avec une suite coûteuse qui apporte peu de valeur ; mais n'omets
pas les contrôles qui protègent les opérations financières ou sensibles.

## 12.2 Définition du terminé

``` markdown
# Définition du terminé — [Projet]

## Comportement
- [ ] Les critères d'acceptation sont respectés.
- [ ] Les règles et invariants métier sont protégés.
- [ ] Les comportements d'échec sont définis.

## Code
- [ ] Les responsabilités et noms sont clairs.
- [ ] Aucune abstraction ou duplication injustifiée n'est ajoutée.
- [ ] Les erreurs conservent un contexte utile.

## Vérification
- [ ] Les tests unitaires pertinents passent.
- [ ] Les tests d'intégration pertinents passent.
- [ ] Un test de non-régression couvre le défaut corrigé.
- [ ] Les risques de sécurité et de concurrence sont examinés.

## Données et exploitation
- [ ] Migration et compatibilité des données vérifiées.
- [ ] Journaux et métriques suffisants.
- [ ] Configuration et secrets protégés.
- [ ] Déploiement et récupération compris.

## Revue et communication
- [ ] Diff relu.
- [ ] Documentation utile actualisée.
- [ ] Limites et risques résiduels communiqués.
```

Marque un élément N/A uniquement si la raison est claire.

------------------------------------------------------------------------

# 13. Intégrer la sécurité dès la conception

La sécurité n'est pas une checklist finale capable de réparer une
conception dangereuse.

## 13.1 Questions à poser tôt

-   Qui peut effectuer cette action ?
-   Quelles données chaque rôle peut-il lire ou modifier ?
-   Un utilisateur peut-il accéder à la ressource d'un autre en
    changeant un identifiant ?
-   Les entrées sont-elles fiables ?
-   Les secrets sont-ils stockés hors du dépôt ?
-   Les journaux exposent-ils des données personnelles, financières ou
    d'authentification ?
-   L'opération peut-elle être abusée par répétition ou gros payload ?
-   Les callbacks externes sont-ils authentifiés ?
-   Les dépendances et runtimes sont-ils maintenus ?
-   Que se passe-t-il si le service d'identité est indisponible ?

## 13.2 Authentification et autorisation sont différentes

L'authentification répond à : **Qui appelle le système ?**

L'autorisation répond à : **Cet acteur peut-il effectuer cette opération
sur cette ressource ?**

Un JWT valide ne signifie pas que l'utilisateur peut modifier tous les
abonnements ou toutes les ventes.

Exemple de politique illustrative : - ADMIN : gérer les utilisateurs et
la configuration globale. - MANAGER : gérer les opérations selon les
permissions métier. - CAISSIER : enregistrer les ventes et gérer les
opérations de caisse autorisées. - GESTIONNAIRE_PRODUCTION : gérer les
opérations de production.

Les permissions réelles doivent être définies selon la politique métier
et appliquées côté serveur.

## 13.3 Protéger les données sensibles

-   Ne jamais committer de mot de passe, clé API, clé privée ou jeton de
    production.
-   Utiliser un gestionnaire de secrets ou un environnement de
    déploiement protégé.
-   Révoquer et renouveler les identifiants exposés.
-   Éviter de journaliser les jetons, identifiants de paiement et
    payloads sensibles complets.
-   Appliquer le moindre privilège aux comptes de base et de service.
-   Vérifier l'autorisation d'accès à chaque ressource concernée.
-   Conserver des traces d'audit pour les opérations sensibles.
-   Définir des règles de conservation et suppression des données
    personnelles.

### Modèle d'analyse de sécurité

``` markdown
# Revue sécurité — [Fonctionnalité]

| Actif | Menace | Impact possible | Contrôle | Vérification |
|---|---|---|---|---|
| Données client | Accès non autorisé | Atteinte à la confidentialité | Autorisation par ressource | Tests d'accès |
| Paiement | Rejeu / doublon | Double débit | Idempotence et réconciliation | Tests de retry |
| Stock | Ajustement non autorisé | Perte financière | Rôles et audit | Tests de permissions |
| Secrets | Exposition dans le dépôt | Compromission | Gestionnaire et scan | Scan du dépôt |

## Frontières de confiance
-

## Scénarios d'abus
-

## Risques résiduels
-
```

------------------------------------------------------------------------

# 14. Performance : mesurer avant d'optimiser

Le travail de performance doit partir d'un problème utilisateur ou
opérationnel, pas de l'impression qu'une méthode « semble lente ».

## 14.1 Boucle d'optimisation

1.  Définir l'objectif de performance.
2.  Mesurer le comportement actuel.
3.  Identifier le goulot d'étranglement.
4.  Formuler une hypothèse précise.
5.  Modifier un élément pertinent.
6.  Mesurer à nouveau dans des conditions comparables.
7.  Vérifier que la correction fonctionnelle est préservée.
8.  Consigner les résultats et compromis.

Mesures utiles : - Latences p50, p95 et p99. - Débit. - Taux d'erreur. -
CPU et mémoire. - Durée des requêtes SQL. - Saturation du pool de
connexions. - Taux de cache. - Profondeur et délai des files.

## 14.2 Exemple : rapport mensuel lent

Un rapport mensuel d'abonnement prend 18 secondes.

Ne commence pas immédiatement par ajouter Redis ou réécrire
l'application.

Examine : 1. Le temps est-il consommé par SQL, Java, la génération du
fichier ou le réseau ? 2. Combien de lignes sont lues ? 3. Les requêtes
sont-elles répétées pour chaque client (N+1) ? 4. Le plan d'exécution
utilise-t-il les bons index ? 5. Le rapport charge-t-il des entités
complètes alors que des projections suffisent ? 6. La génération du
fichier applique-t-elle des traitements coûteux à chaque cellule ? 7.
Faut-il charger toutes les données en mémoire ?

Améliorations possibles, après preuve : - Ajouter un index adapté aux
filtres et jointures réels. - Remplacer les requêtes répétées par une
jointure ou un chargement groupé. - Sélectionner uniquement les colonnes
nécessaires. - Agréger en base lorsque c'est pertinent. - Diffuser les
gros exports progressivement. - Mettre en cache uniquement les données
dont l'invalidation est maîtrisée.

Un rapport plus rapide mais incorrect reste incorrect. Vérifie les
totaux et dates limites après optimisation.

### Fiche d'investigation de performance

``` markdown
# Investigation performance — [Scénario]

## Impact utilisateur / métier
-

## Objectif
Exemple : p95 inférieur à 2 secondes pour 20 000 lignes.

## Référence initiale
- Jeu de données :
- Environnement :
- p50 / p95 / p99 :
- Débit :
- Ressources :

## Preuve du goulot
-

## Hypothèse
-

## Modification
-

## Résultats dans des conditions comparables
-

## Vérifications fonctionnelles
-

## Compromis / suites
-
```

------------------------------------------------------------------------

# 15. Observabilité : rendre la production compréhensible

Un système qui fonctionne mais ne peut pas être diagnostiqué coûte cher
à exploiter.

## 15.1 Trois signaux pratiques

-   **Journaux :** que s'est-il passé et dans quel contexte ?
-   **Métriques :** à quelle fréquence et avec quelle gravité ?
-   **Traces :** où le temps a-t-il été consommé à travers les
    composants ?

Pour un petit monolithe, des journaux structurés et quelques métriques
utiles peuvent suffire. Le traçage distribué devient plus pertinent
lorsque les requêtes traversent plusieurs services ou traitements
asynchrones.

## 15.2 Signaux utiles pour les ventes

-   Nombre de ventes tentées et réussies.
-   Refus pour stock insuffisant.
-   Échecs de transaction.
-   Paiements en attente de réconciliation.
-   Latence et taux d'erreur API.
-   Utilisation du pool de connexions.

Utilise des identifiants stables comme l'ID de vente et l'ID de
corrélation. N'utilise pas les noms, emails, jetons ou autres données
sensibles comme labels de métriques.

## 15.3 Question opérationnelle

Pour chaque fonctionnalité critique, demande-toi :

> Si elle tombe en panne en production à 02 h, quelles preuves
> permettront de déterminer ce qui a échoué, qui est affecté et si des
> données doivent être réconciliées ?

------------------------------------------------------------------------

# PARTIE V --- Décisions techniques et pratiques d'équipe

# 16. Consigner les décisions d'architecture importantes

Un ADR (*Architecture Decision Record*) conserve le raisonnement d'une
décision que les futurs mainteneurs devraient autrement redécouvrir.

Rédige un ADR lorsqu'une décision : - A un coût durable significatif. -
Affecte plusieurs modules ou équipes. - Introduit une dépendance
externe. - Contraint la propriété des données ou un contrat public. -
Présente plusieurs alternatives plausibles avec des compromis non
évidents.

N'en rédige pas pour chaque classe ou petit refactoring.

## 16.1 Exemple ADR : protéger le stock contre les ventes concurrentes

``` markdown
# ADR-0001 — Empêcher le stock négatif lors de ventes concurrentes

- Statut : Accepté
- Date : AAAA-MM-JJ

## Contexte
Plusieurs caissiers peuvent soumettre des ventes simultanément.
Une séquence lecture-vérification-écriture peut laisser deux transactions
observer le même stock disponible.

## Décision
Utiliser une mise à jour conditionnelle en base qui diminue le stock
uniquement si le produit est actif et si la quantité est suffisante.
Exécuter la mise à jour, l'enregistrement de la vente et du mouvement
dans une même transaction.

## Alternatives examinées
1. Lecture puis mise à jour au niveau applicatif.
2. Verrouillage pessimiste de ligne.
3. Mise à jour SQL conditionnelle.
4. Vérification de version optimiste.

## Raisons
L'invariant peut être exprimé dans une instruction atomique de base.
La solution ne dépend pas uniquement d'une vérification applicative.

## Conséquences
- Le repository expose le nombre de lignes modifiées.
- Le service traduit l'échec en résultat métier.
- Des tests d'intégration vérifient les requêtes concurrentes.
- La transaction englobe toutes les écritures de base concernées.

## Risques / limites
- La configuration de base et de transaction doit être vérifiée.
- Les paiements externes ne font pas partie de cette transaction.
- Les interblocages et retries restent à considérer.

## Réexaminer lorsque
Le stock est réparti entre plusieurs bases ou services.
```

### Modèle ADR

``` markdown
# ADR-[numéro] — [Titre de la décision]

- Statut : Proposé / Accepté / Remplacé
- Date :
- Responsables :

## Contexte
Quelle situation impose une décision ?

## Critères
Correction, délai, coût, sécurité, performance ?

## Options examinées
1.
2.
3.

## Décision
Que choisit-on ?

## Raisons
Pourquoi cette option est-elle préférable ici ?

## Conséquences
- Positives :
- Négatives :
- Opérationnelles :
- Migration :
- Sécurité :

## Risques et hypothèses
-

## Conditions de réexamen
Quelle preuve justifierait un changement ?
```

------------------------------------------------------------------------

# 17. Relire le code pour la correction et la maintenabilité

Une revue de code est une discussion technique sur le changement, pas un
jugement sur son auteur.

## 17.1 Ordre de revue recommandé

1.  **Problème :** le changement répond-il au besoin ?
2.  **Correction :** règles métier et cas limites sont-ils gérés ?
3.  **Intégrité des données :** un état partiel ou incohérent est-il
    possible ?
4.  **Sécurité :** autorisation et exposition des données sont-elles
    correctes ?
5.  **Échecs :** que se passe-t-il si une dépendance échoue ?
6.  **Conception :** responsabilités et frontières sont-elles
    compréhensibles ?
7.  **Tests :** vérifient-ils le comportement et les risques ?
8.  **Maintenabilité :** un autre développeur pourra-t-il faire évoluer
    le code ?
9.  **Périmètre :** le changement contient-il du refactoring sans
    rapport ?

## 17.2 Rendre les commentaires exploitables

Faible :

> « C'est mauvais. »

Meilleur :

> « Deux requêtes concurrentes peuvent lire le même stock avant la mise
> à jour. Pourrions-nous appliquer la condition de disponibilité dans la
> mise à jour SQL et ajouter un test d'intégration avec deux ventes
> simultanées ? »

Un commentaire utile identifie : - Le problème précis. - Pourquoi il est
important. - Une direction possible. - Son caractère bloquant ou
simplement suggéré.

### Checklist de revue

``` markdown
# Revue — [Pull request]

## Besoin
- [ ] Problème et critères d'acceptation clairs.
- [ ] Comportement attendu implémenté.
- [ ] Périmètre maîtrisé.

## Correction
- [ ] Règles métier respectées.
- [ ] Valeurs limites couvertes.
- [ ] Concurrence traitée si nécessaire.
- [ ] Transactions et échecs partiels compris.

## Sécurité
- [ ] Autorisation appliquée côté serveur.
- [ ] Données sensibles protégées.
- [ ] Entrées externes considérées comme non fiables.
- [ ] Aucun secret committé.

## Conception
- [ ] Responsabilités claires.
- [ ] Dépendances appropriées.
- [ ] Pas d'abstraction injustifiée.
- [ ] Connaissances métier non dupliquées.

## Vérification
- [ ] Tests pertinents passés.
- [ ] Test de non-régression inclus.
- [ ] Migration et compatibilité vérifiées.
- [ ] Journaux utiles au diagnostic.

## Décision
- [ ] Approuvée
- [ ] Modifications demandées
- [ ] Discussion nécessaire
```

------------------------------------------------------------------------

# 18. Communiquer clairement le travail d'ingénierie

Un résultat technique peut échouer organisationnellement si ses risques,
hypothèses et impacts ne sont pas communiqués.

| Interlocuteur | Informations utiles |
|---|---|
| Client / responsable produit | Impact utilisateur, comportement, périmètre, compromis |
| Développeur | Contrats, conception, tests, dépendances |
| Exploitation | Déploiement, configuration, surveillance, récupération |
| Sécurité | Actifs, frontières de confiance, menaces, contrôles |
| Mainteneur futur | Pourquoi la décision existe et quand la réexaminer |

### Modèle de compte rendu technique

``` markdown
# Point d'avancement — [Fonctionnalité / incident / décision]

## Résumé
-

## Impact métier ou utilisateur
-

## Changements effectués
-

## Preuves
- Tests :
- Mesures :
- Journaux / surveillance :
- Revue :

## Limites connues
-

## Risques
-

## Actions suivantes
| Action | Responsable | Échéance |
|---|---|---|
| | | |
```

Distingue clairement ce qui est vérifié de ce qui reste supposé.

------------------------------------------------------------------------

# PARTIE VI --- Livraison et amélioration continue

# 19. Livrer en sécurité

Une fonctionnalité n'est pas terminée lorsqu'elle est fusionnée. Elle
l'est lorsqu'elle peut être exploitée sans risque non maîtrisé.

## 19.1 Avant le déploiement

-   Vérifier l'artefact et sa version.
-   Relire la configuration propre à l'environnement.
-   Vérifier l'injection sécurisée des secrets.
-   Contrôler l'ordre et la compatibilité des migrations.
-   Vérifier permissions et identifiants externes.
-   Préparer surveillance et alertes.
-   Définir le rollback ou le correctif en avant.
-   Préparer la réconciliation des données pour les parcours critiques.

## 19.2 Discipline de migration de base

Pour une base en production, pense à la compatibilité ascendante et
descendante.

Une évolution de colonne potentiellement cassante peut suivre ce schéma
:

1.  Ajouter la nouvelle colonne nullable.
2.  Déployer un code capable de lire l'ancienne et la nouvelle
    représentation.
3.  Migrer les données existantes.
4.  Vérifier les données.
5.  Basculer lectures et écritures vers la nouvelle représentation.
6.  Supprimer l'ancienne colonne dans une livraison ultérieure, lorsque
    la compatibilité n'est plus nécessaire.

La séquence exacte dépend du système et du mode de déploiement. Une
migration qui réussit sur une base locale vide n'est pas automatiquement
sûre.

## 19.3 Un rollback applicatif n'est pas toujours un rollback de données

Avant la livraison, demande-toi : - L'ancienne version peut-elle lire le
nouveau schéma ? - Les nouvelles données sont-elles représentables par
l'ancienne version ? - Un rollback ferait-il perdre des transactions
utilisateur ? - Une migration compensatrice serait-elle plus sûre ? -
Une réconciliation est-elle nécessaire ?

Pour les données financières, préserver un historique auditable est
généralement plus sûr que modifier ou supprimer silencieusement des
transactions.

### Checklist de livraison

``` markdown
# Livraison — [Version]

## Artefact
- Version / commit :
- Environnement :
- Responsable :

## Avant déploiement
- [ ] Build et tests réussis.
- [ ] Configuration vérifiée.
- [ ] Secrets disponibles et valides.
- [ ] Migration relue et testée.
- [ ] Besoin de sauvegarde / récupération vérifié.
- [ ] Surveillance et alertes prêtes.

## Déploiement
- [ ] Déploiement terminé.
- [ ] Health checks réussis.
- [ ] Smoke tests réussis.
- [ ] Parcours utilisateur critique vérifié.

## Après déploiement
- [ ] Taux d'erreur contrôlé.
- [ ] Latence contrôlée.
- [ ] Indicateurs métier contrôlés.
- [ ] Aucune incohérence inattendue observée.

## Récupération
- Plan de rollback / correctif :
- Plan de réconciliation :
- Responsable de la décision :
```

------------------------------------------------------------------------

# 20. Améliorer progressivement sans créer du travail inutile

La règle du Boy Scout peut être utile : laisser une zone de code un peu
meilleure après y être intervenu, sans transformer chaque tâche en grand
refactoring.

## 20.1 Séquence de refactoring sûre

1.  Identifier le code difficile à comprendre ou modifier.
2.  Établir le comportement actuel par des tests ou une caractérisation.
3.  Faire un changement structurel limité.
4.  Exécuter les tests.
5.  Relire le diff.
6.  Répéter seulement si l'amélioration reste dans le périmètre.

Un refactoring doit préserver le comportement observable. Si le
comportement change, traite-le comme une fonctionnalité ou une
correction et teste-le comme tel.

## 20.2 Savoir quand ne pas refactorer

Évite un refactoring large lorsque : - Le besoin est encore flou. - Le
code est peu testé et le risque élevé. - Le délai est critique et le
refactoring sans rapport. - L'abstraction proposée est spéculative. -
L'amélioration ne peut pas être expliquée par une réduction de coût ou
de risque.

Consigne les travaux plus larges séparément au lieu de les cacher dans
une pull request sans rapport.

------------------------------------------------------------------------

# PARTIE VII --- Étude de cas complète

# 21. Cas de bout en bout : enregistrer une vente en boulangerie de manière fiable

Cette étude montre comment les pratiques précédentes s'enchaînent. Elle
est illustrative : adapte les règles au fonctionnement réel de
l'entreprise.

## 21.1 Contexte

Une boulangerie vend ses produits via une application web utilisée par
des caissiers. L'application stocke les produits, le stock disponible,
les ventes et les mouvements de stock dans PostgreSQL. Deux caissiers
peuvent travailler simultanément.

**Objectif métier :** enregistrer les ventes de manière fiable et
empêcher un stock négatif.

**Périmètre initial :** - Vendre un produit existant. - Quantité
exprimée dans l'unité configurée du produit. - Paiement en espèces. -
Seul un caissier autorisé peut effectuer l'opération. - Vente et
mouvement de stock doivent être cohérents.

**Hors périmètre initial :** - Remises. - Remboursements et
annulations. - Mobile money. - Livraison. - Paniers multi-produits. -
Reporting complexe.

Ces éléments peuvent être ajoutés dans des incréments séparés après
validation du premier parcours.

## 21.2 Étape 1 --- Rédiger le brief

``` markdown
# Brief — Enregistrer une vente en espèces

## Problème
Les caissiers doivent enregistrer les ventes tout en gardant le stock exact.

## Acteur
Caissier authentifié et autorisé.

## Résultat
Une vente réussie est enregistrée et le stock correspondant est diminué.

## Scénario principal
Étant donné un produit actif avec un stock suffisant,
lorsqu'un caissier autorisé soumet une quantité positive,
alors le système enregistre la vente et le mouvement de stock,
puis diminue le stock disponible de cette quantité.

## Règles métier
1. Le produit existe.
2. Le produit est actif et vendable.
3. La quantité est positive.
4. L'unité correspond au produit.
5. Le stock est suffisant.
6. Vente et mouvement sont validés ensemble.
7. Le stock ne devient jamais négatif.

## Comportements d'échec
- Quantité invalide : refus.
- Produit inconnu : résultat introuvable.
- Produit inactif : refus métier.
- Stock insuffisant : refus sans modification du stock.
- Erreur de persistance : annulation de la transaction.
- Conflit concurrent : seules les opérations préservant l'invariant réussissent.

## Critères d'acceptation
- [ ] Vente normale : stock diminué correctement.
- [ ] Épuisement exact autorisé selon la règle métier.
- [ ] Stock insuffisant : aucune vente créée.
- [ ] Quantités invalides refusées.
- [ ] Requêtes concurrentes sans stock négatif.
- [ ] Utilisateur non autorisé refusé.
- [ ] Aucun état partiel après échec.
```

## 21.3 Étape 2 --- Identifier faits et inconnues

| Élément | Classification | Action |
|---|---|---|
| Le produit possède une quantité disponible | Fait à vérifier dans le schéma | Examiner le modèle produit/stock |
| Le rôle caissier existe | Fait à vérifier | Examiner la politique d'accès |
| Deux caissiers peuvent travailler simultanément | Inconnue | Confirmer le processus réel |
| Une annulation restaure le stock | Inconnue | Décider avec le responsable métier ; exclure du premier incrément |
| Le stock est décimal | Inconnue | Examiner unités et précision SQL |
| Le prix doit rester historique | Question métier | Confirmer si le prix est figé à la vente |

N'implémente pas l'annulation ou l'historisation du prix selon ton
intuition.

## 21.4 Étape 3 --- Définir le contrat métier

**Commande :**

`RecordSale(productId, quantity, unit, paymentMethod, actorId, idempotencyKey)`

Le contrat exact peut évoluer selon les règles confirmées.

**Préconditions** - Appelant authentifié et autorisé. - Produit existant
et actif. - Quantité positive. - Unité compatible. - Stock suffisant.

**Postconditions en cas de réussite** - Une vente est enregistrée. - Un
mouvement de stock correspondant est enregistré. - Le stock diminue de
la quantité vendue. - Le prix et l'unité convenus sont conservés. - La
transaction est validée.

**Invariant** - Le stock disponible n'est jamais négatif.

## 21.5 Étape 4 --- Concevoir le modèle de données minimal

Une possibilité relationnelle :

``` sql
CREATE TABLE product (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    status VARCHAR(20) NOT NULL,
    available_quantity NUMERIC(14, 3) NOT NULL,
    CONSTRAINT ck_product_quantity_nonnegative
        CHECK (available_quantity >= 0)
);

CREATE TABLE sale (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES product(id),
    quantity NUMERIC(14, 3) NOT NULL,
    unit_price NUMERIC(14, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_sale_quantity_positive CHECK (quantity > 0),
    CONSTRAINT ck_sale_price_nonnegative CHECK (unit_price >= 0)
);

CREATE TABLE stock_movement (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES product(id),
    sale_id BIGINT NOT NULL REFERENCES sale(id),
    movement_type VARCHAR(20) NOT NULL,
    quantity NUMERIC(14, 3) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_movement_quantity_positive CHECK (quantity > 0)
);
```

Ce schéma est pédagogique, pas une base de production complète. Un vrai
système peut nécessiter devise, acteur, session de caisse, date métier,
conversion d'unités, métadonnées d'audit, références d'annulation et
index. Le prix de vente doit généralement être un instantané historique
si les changements ultérieurs de prix produit ne doivent pas modifier
les ventes passées.

## 21.6 Étape 5 --- Définir le contrat API

Requête illustrative :

``` http
POST /api/sales
Authorization: Bearer <access-token>
Idempotency-Key: 2d8f...
Content-Type: application/json
```

``` json
{
  "productId": 42,
  "quantity": 5,
  "unit": "PIECE",
  "paymentMethod": "CASH"
}
```

Réponse de succès illustrative :

``` http
HTTP/1.1 201 Created
```

``` json
{
  "saleId": 981,
  "productId": 42,
  "quantity": 5,
  "unit": "PIECE",
  "paymentMethod": "CASH",
  "status": "RECORDED"
}
```

Erreur métier illustrative :

``` http
HTTP/1.1 409 Conflict
```

``` json
{
  "code": "INSUFFICIENT_STOCK",
  "message": "La quantité demandée n'est pas disponible.",
  "traceId": "7f2d..."
}
```

Le statut HTTP et le format exact doivent respecter les conventions de
l'API du projet.

## 21.7 Étape 6 --- Implémenter par incréments fins

**Incrément A : domaine** - Valider la quantité positive. - Exprimer la
vendabilité. - Définir la diminution du stock. - Tester les règles
unitaires.

**Incrément B : persistance** - Ajouter la migration. - Implémenter la
mise à jour conditionnelle. - Persister vente et mouvement dans une
transaction. - Tester le rollback en intégration.

**Incrément C : API et sécurité** - Ajouter DTO de requête et réponse. -
Appliquer la permission caissier. - Mapper les erreurs métier. - Tester
les accès non autorisés.

**Incrément D : exploitation** - Ajouter ID de corrélation et journaux
structurés. - Ajouter métriques de réussite et refus. - Vérifier la
configuration de déploiement. - Exécuter un smoke test.

N'implémente pas tous les moyens de paiement avant d'avoir vérifié le
premier parcours de vente.

## 21.8 Étape 7 --- Vérifier avec une matrice de tests

| ID | Scénario | Résultat attendu |
|---|---|---|
| T01 | Produit actif, stock 20, vente 5 | Réussite ; stock 15 |
| T02 | Stock 5, vente 5 | Réussite si épuisement exact autorisé ; stock 0 |
| T03 | Stock 5, vente 6 | Refus ; stock reste 5 |
| T04 | Quantité 0 | Erreur de validation |
| T05 | Quantité -2 | Erreur de validation |
| T06 | Produit inconnu | Introuvable |
| T07 | Produit inactif | Refus métier |
| T08 | Mauvaise unité | Refus de validation / domaine |
| T09 | Erreur DB après mise à jour du stock mais avant commit | Rollback ; aucune vente ni mouvement |
| T10 | Appelant sans permission caissier | Forbidden |
| T11 | Même clé d'idempotence soumise deux fois | Une vente logique ; résultat répété stable |
| T12 | Deux tentatives simultanées pour les dernières unités | Aucun stock négatif ; résultats cohérents |

Pour T09, le test doit réellement provoquer une erreur après la première
écriture et avant le commit. Simuler un appel repository ne prouve pas
le rollback PostgreSQL.

## 21.9 Étape 8 --- Relire l'implémentation

-   Le stock peut-il devenir négatif en concurrence ?
-   Le statut et l'unité du produit sont-ils vérifiés ?
-   Le prix historique est-il préservé ?
-   Vente, mouvement et stock sont-ils atomiques ?
-   Un retry peut-il créer une vente en double ?
-   L'acteur est-il enregistré pour l'audit ?
-   Les erreurs sont-elles sûres et utiles ?
-   L'opération peut-elle être diagnostiquée en production ?
-   Les migrations sont-elles compatibles avec le déploiement ?

## 21.10 Étape 9 --- Livrer et observer

Après déploiement : 1. Vérifier la santé de l'application. 2. Effectuer
une vente de contrôle si l'environnement le permet. 3. Vérifier la vente
et le mouvement de stock. 4. Contrôler les métriques de ventes et de
stock. 5. Examiner les erreurs et le comportement de la base. 6.
Vérifier les refus d'autorisation inattendus. 7. Communiquer les limites
connues.

## 21.11 Ce que cet exemple enseigne

Le résultat important n'est pas le code Java ou SQL précis. La séquence
transférable est :

1.  Transformer une demande vague en résultat observable.
2.  Clarifier les règles métier avant de concevoir les classes.
3.  Identifier les incertitudes et étudier les inconnues à risque.
4.  Définir préconditions, postconditions et invariants.
5.  Choisir le mécanisme de cohérence adéquat le plus simple.
6.  Construire une tranche fonctionnelle complète.
7.  Tester les cas normaux, limites, erreurs et concurrence.
8.  Examiner sécurité, exploitation et intégrité des données.
9.  Livrer avec des preuves et un plan de récupération.

------------------------------------------------------------------------

# PARTIE VIII --- Modèles réutilisables

# 22. Brief de découverte de projet

``` markdown
# Découverte — [Projet]

## Problème et utilisateurs
-

## Processus actuel
-

## Résultats recherchés
-

## Périmètre
### Inclus
-
### Exclu
-

## Exigences fonctionnelles
-

## Exigences de qualité
- Disponibilité :
- Performance :
- Sécurité :
- Confidentialité :
- Fiabilité :
- Maintenabilité :

## Contraintes
- Délai :
- Budget :
- Compétences :
- Technologies :
- Infrastructure :
- Réglementation / exploitation :

## Faits
-

## Hypothèses
-

## Inconnues
-

## Indicateurs de succès
-

## Première tranche fonctionnelle
-
```

# 23. Brief de fonctionnalité

``` markdown
# Fonctionnalité — [Nom]

## Problème
-

## Acteur
-

## Résultat attendu
-

## Scénario principal
Étant donné ...
Lorsque ...
Alors ...

## Scénarios alternatifs / erreurs
-

## Règles métier
1.
2.
3.

## Données nécessaires
-

## Sécurité et permissions
-

## Exigences de qualité
-

## Critères d'acceptation
- [ ]
- [ ]

## Dépendances
-

## Risques et inconnues
-

## Hors périmètre
-

## Définition du terminé
- [ ] Comportement vérifié
- [ ] Invariants protégés
- [ ] Tests passés
- [ ] Erreurs examinées
- [ ] Sécurité examinée
- [ ] Documentation utile actualisée
- [ ] Code relu
```

# 24. Registre des risques

``` markdown
# Registre — [Projet / fonctionnalité]

| ID | Risque | Probabilité | Impact | Détection | Atténuation | Responsable | Statut |
|---|---|---|---|---|---|---|---|
| R-01 | | Faible/Moyenne/Élevée | Faible/Moyen/Élevé | | | | Ouvert |

## Seuil d'escalade
Quels risques nécessitent une revue métier ou architecture ?

## Date de revue
-
```

# 25. Stratégie de tests

``` markdown
# Stratégie de tests — [Fonctionnalité]

## Règles métier critiques
-

## Tests unitaires
-

## Tests d'intégration
-

## Tests API / contrats
-

## Tests d'acceptation
-

## Tests de sécurité
-

## Tests de concurrence
-

## Tests de performance
-

## Données et environnement de test
-

## Lacunes connues
-

## Commandes à exécuter
-

## Preuves / résultats
-
```

# 26. Investigation technique

``` markdown
# Investigation — [Question]

## Problème / incertitude
-

## Décision concernée
-

## Éléments disponibles
-

## Hypothèses
-

## Expériences
-

## Résultats
-

## Conclusion
-

## Décision recommandée
-

## Limites
-

## Suites
-
```

# 27. Rapport d'incident

``` markdown
# Incident — [Titre court]

## Résumé
-

## Chronologie
| Heure | Événement |
|---|---|
| | |

## Impact utilisateur / métier
-

## Détection
-

## Cause racine
-

## Facteurs contributifs
-

## Résolution
-

## Intégrité / réconciliation des données
-

## Ce qui a bien fonctionné
-

## Ce qui a mal fonctionné
-

## Actions préventives
| Action | Responsable | Échéance |
|---|---|---|
| | | |

## Vérification
Comment saurons-nous que la correction fonctionne ?
-
```

# 28. Description de pull request

``` markdown
## Quel problème cette évolution résout-elle ?
-

## Quels changements ont été faits ?
-

## Pourquoi cette approche ?
-

## Comment les tests ont-ils été exécutés ?
-

## Impact données / migration
-

## Impact sécurité
-

## Impact exploitation
-

## Captures / exemples (si pertinent)
-

## Limites connues
-
```

# 29. Revue hebdomadaire d'ingénierie

``` markdown
# Revue hebdomadaire — [Semaine]

## Livré
-

## Preuves de qualité
- Tests :
- Revues :
- Déploiements :
- Surveillance :

## Défauts / incidents
-

## Risques et blocages
-

## Dette technique à traiter
-

## Apprentissages
-

## Priorités suivantes
-

## Une hypothèse à vérifier
-
```

------------------------------------------------------------------------

# PARTIE IX --- Référence rapide pour décider

# 30. Quelle technique utiliser ?

| Si le problème est... | Commencer par... | Éviter... |
|---|---|---|
| Besoin métier flou | Questions et exemples concrets | Concevoir immédiatement des classes |
| Comportement externe inconnu | Spike limité dans le temps | Construire toute l'intégration sur des suppositions |
| Architecture bout en bout incertaine | Tranche fonctionnelle | Construire toutes les couches isolément |
| Règle métier dupliquée | Source de vérité unique | Extraire aveuglément chaque ligne ressemblante |
| Calcul métier complexe | Table de décision et exemples | Cacher les règles dans un gros service générique |
| État invalide | Invariant métier et contrainte DB | Compter uniquement sur le frontend |
| Mise à jour concurrente | Analyse de concurrence et test d'intégration | Supposer qu'une transaction résout toutes les courses |
| Retries en double | Contrat d'idempotence | Répéter aveuglément une commande non idempotente |
| Requête lente | Mesure et plan d'exécution | Ajouter un cache prématurément |
| Incident difficile | Journaux, métriques, traces et reproduction | Modifier le code au hasard |
| Migration risquée | Compatibilité et plan de migration | Exécuter une migration destructive non testée |
| Couplage croissant | Revue des dépendances et responsabilités | Introduire un système distribué par défaut |
| Défaut récurrent | Analyse de cause racine et test de régression | Corriger uniquement le symptôme visible |

# 31. Principes d'ingénierie en un coup d'œil

| Principe | Interprétation pratique |
|---|---|
| Comprendre le problème | Optimiser le résultat utilisateur, pas l'implémentation demandée |
| Séparer faits et hypothèses | Rendre l'incertitude visible et vérifiable |
| DRY | Garder chaque connaissance métier faisant autorité |
| Orthogonalité | Limiter l'impact des changements |
| Réversibilité | Traiter les décisions coûteuses consciemment |
| Langage métier | Faire communiquer l'intention du domaine par le code |
| Contrats | Définir entrées, résultats et échecs valides |
| Invariants | Protéger les vérités qui doivent toujours rester vraies |
| Tranches fonctionnelles | Intégrer tôt un parcours fin mais réel |
| Prototypage | Apprendre sur une inconnue précise avant de s'engager |
| Échec explicite | Refuser clairement les états invalides à la bonne frontière |
| Programmation défensive | Protéger les frontières et invariants critiques |
| Tests automatisés | Produire des preuves répétables |
| Tests de régression | Éviter le retour des défauts connus |
| Mesure | Optimiser sur la base de preuves |
| Observabilité | Rendre la production diagnostiquable |
| Amélioration continue | Faire évoluer le système progressivement et sûrement |
| Communication claire | Partager contexte, preuves, décisions et risques |

------------------------------------------------------------------------

# 32. Workflow de référence pour chaque projet

Utilise cette séquence comme point de départ pour une fonctionnalité
significative. Ignore les étapes réellement non pertinentes, mais ne
contourne pas un risque critique pour aller plus vite.

``` text
1. DÉCOUVRIR
   Comprendre utilisateurs, processus, résultat et contraintes.
             |
             v
2. SPÉCIFIER
   Décrire scénarios, règles, critères et exclusions.
             |
             v
3. INVESTIGUER
   Séparer faits, hypothèses, inconnues et risques majeurs.
             |
             v
4. DÉCIDER
   Choisir la solution adéquate la plus simple ; documenter les choix coûteux.
             |
             v
5. DÉCOUPER
   Diviser en livrables petits avec dépendances et vérifications.
             |
             v
6. PROUVER
   Utiliser un spike pour les inconnues et une tranche fonctionnelle pour l'intégration.
             |
             v
7. CONSTRUIRE
   Implémenter une tranche complète avec des contrats explicites.
             |
             v
8. VÉRIFIER
   Tester cas normaux, limites, erreurs, sécurité et concurrence.
             |
             v
9. RELIRE
   Examiner correction, intégrité des données, conception et exploitation.
             |
             v
10. LIVRER
    Déployer prudemment, tester, observer et conserver une possibilité de récupération.
             |
             v
11. APPRENDRE
    Recueillir les retours, corriger les causes et améliorer progressivement.
```

# 33. Checklist finale --- avant de déclarer une fonctionnalité terminée

## Problème et périmètre

-   [ ] Le problème utilisateur est compris.
-   [ ] Le résultat attendu est observable.
-   [ ] Périmètre et exclusions sont explicites.
-   [ ] Les hypothèses importantes sont vérifiées ou consignées.

## Conception

-   [ ] Les règles métier sont explicites.
-   [ ] Contrats et invariants sont définis.
-   [ ] La solution est la plus simple qui protège les besoins réels.
-   [ ] Dépendances et frontières sont compréhensibles.
-   [ ] Les décisions coûteuses ont une justification consignée.

## Implémentation

-   [ ] Une tranche fonctionnelle complète existe.
-   [ ] Les entrées sont validées aux bonnes frontières.
-   [ ] Les règles métier ne peuvent pas être contournées par un autre
    point d'entrée.
-   [ ] Transactions et concurrence sont traitées si nécessaire.
-   [ ] Les erreurs sont explicites et conservent leur cause utile.
-   [ ] Les informations sensibles sont protégées.

## Vérification

-   [ ] Les tests unitaires couvrent les règles principales.
-   [ ] Les tests d'intégration couvrent l'infrastructure importante.
-   [ ] Les critères d'acceptation sont vérifiés.
-   [ ] Les cas limites et d'échec sont testés.
-   [ ] Les défauts corrigés ont des tests de non-régression.
-   [ ] Les risques de sécurité et de performance sont examinés.

## Livraison

-   [ ] La revue de code est terminée.
-   [ ] Les migrations sont sûres.
-   [ ] Configuration et secrets sont corrects.
-   [ ] Journaux et métriques sont suffisants.
-   [ ] Déploiement et récupération sont compris.
-   [ ] La documentation utile est actualisée.
-   [ ] Les risques résiduels sont communiqués.

------------------------------------------------------------------------

# Principe final

L'ingénierie pragmatique ne consiste pas à utiliser tous les patrons, à
écrire le maximum de documentation ou à construire l'architecture la
plus sophistiquée.

Elle consiste à prendre de bonnes décisions dans un contexte donné :

-   Comprendre avant d'implémenter.
-   Vérifier les hypothèses au lieu de les traiter comme des faits.
-   Réduire tôt les incertitudes importantes.
-   Préférer la conception adéquate la plus simple qui protège les vrais
    besoins.
-   Construire et intégrer par petits incréments complets.
-   Protéger les invariants métier aux frontières appropriées.
-   Tester les échecs et la concurrence, pas seulement le scénario
    idéal.
-   Mesurer avant d'optimiser.
-   Rendre le comportement de production observable.
-   Livrer en comprenant les risques et les moyens de récupération.
-   Améliorer le système sans transformer chaque tâche en réécriture.

**Le niveau professionnel n'est pas « le code fonctionne sur ma machine
». C'est : « le comportement est compris, les risques importants sont
maîtrisés, le résultat est vérifié et un autre ingénieur peut le
maintenir ».**
