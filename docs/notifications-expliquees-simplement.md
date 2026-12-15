# Les notifications, expliquées simplement

Imagine que la boulangerie ait un tableau d'annonces. Quand quelque chose d'important
arrive, le système écrit une annonce, la montre aux bonnes personnes et se souvient
de qui l'a lue.

## Comment une annonce est créée

1. Une action se termine, par exemple une vente est payée.
2. Le système attend que cette action soit bien enregistrée.
3. Il fabrique une notification avec un identifiant, un type, un message, un montant
   éventuel et une date.
4. Il choisit les rôles qui peuvent la voir.
5. Il essaie de la sauvegarder dans PostgreSQL, puis l'envoie tout de suite aux
   personnes connectées à ce serveur.

Si la sauvegarde échoue, l'envoi immédiat aux personnes connectées est quand même
essayé. Mais l'annonce ne sera alors pas conservée en base et les autres serveurs ne
pourront pas la relayer.

## Qui voit quelle notification ?

Chaque notification possède une liste de rôles autorisés, appelée son « audience ».
Par exemple :

| Type d'annonce | Rôles qui peuvent la voir |
|---|---|
| Vente payée ou annulée | Administrateur, manager, caissier |
| Alerte de stock | Administrateur, manager, gestionnaire de production |
| Type nouveau ou inconnu | Administrateur et manager seulement |

Cette liste est définie à un seul endroit dans `NotificationAudience`. Le serveur
filtre aussi les annonces quand quelqu'un demande sa liste : connaître l'adresse
WebSocket ne suffit donc pas pour voir une annonce.

## Comment l'annonce arrive tout de suite

Le navigateur ouvre une connexion WebSocket, un peu comme un talkie-walkie qui reste
allumé. Le serveur envoie les nouvelles annonces sans attendre que le navigateur
redemande la liste.

Chaque rôle a son propre canal (« topic ») :

- `/topic/notifications/ADMIN`
- `/topic/notifications/MANAGER`
- `/topic/notifications/CAISSIER`
- `/topic/notifications/GESTIONNAIRE_PRODUCTION`

Le navigateur ne peut écouter que les canaux correspondant aux rôles de la personne
connectée. Le contrôle est fait au moment de l'abonnement. Un navigateur ne peut pas
non plus envoyer lui-même de fausses annonces sur les canaux `/topic`.

## Pourquoi il y a une base de données et un relais

Chaque serveur de l'application a ses propres connexions WebSocket. Si une annonce
est créée sur le serveur A, les personnes connectées au serveur B ne l'entendent pas
directement.

Pour régler cela :

1. Le serveur A sauvegarde l'annonce dans PostgreSQL.
2. Environ une fois par seconde, chaque serveur vérifie la base pour trouver les
   nouvelles annonces.
3. Un serveur qui en trouve une la diffuse à ses propres navigateurs.
4. Il relit aussi un petit morceau du passé pour ne pas rater une annonce si des
   sauvegardes se terminent dans un ordre inhabituel.
5. Les identifiants déjà diffusés évitent de montrer deux fois la même annonce.

Quand un serveur démarre, il ne renvoie pas tout l'historique aux navigateurs : il
se place au niveau des annonces déjà présentes et attend les nouvelles.

## Comment le système se souvient des lectures

« Lu » ne veut pas dire que tout le monde a lu l'annonce. Cela veut dire qu'une
personne précise l'a lue.

La base garde une petite ligne avec l'identifiant de l'annonce et celui de la
personne. Ainsi, lire une annonce ne la marque pas comme lue pour les autres.
La liste, le compteur de non-lues, « marquer comme lue » et « tout marquer comme lu »
utilisent cette règle.

## Les boutons de notifications

L'API sous `/api/v1/notifications` permet à la personne connectée de :

- voir ses annonces, éventuellement seulement celles qui ne sont pas lues ;
- voir son nombre d'annonces non lues ;
- marquer une annonce comme lue, si elle a le droit de la voir ;
- marquer toutes ses annonces visibles comme lues.

Seuls les administrateurs et managers peuvent vider toutes les notifications.

## Limites utiles à connaître

- La liste renvoie au maximum les 200 annonces les plus récentes.
- Les annonces plus vieilles que 30 jours sont supprimées automatiquement.
- Les messages sont limités à 1 000 caractères.
- PostgreSQL garde les annonces pour qu'elles survivent aux redémarrages et soient
  visibles par toutes les instances.

## Où regarder dans le code ?

| Fichier | Son travail |
|---|---|
| `NotificationEventListener` | Transforme les événements métier en notifications |
| `NotificationAudience` | Choisit les rôles autorisés |
| `NotificationBroadcaster` | Envoie les annonces aux topics WebSocket par rôle |
| `NotificationSubscriptionInterceptor` | Vérifie les abonnements et bloque les publications client |
| `NotificationRelay` | Relaye les annonces de la base aux autres instances |
| `internal/JpaNotificationStore` | Sauvegarde et lit les annonces dans PostgreSQL |
| `controller/NotificationController` | Fournit les opérations de liste et de lecture à l'API |
