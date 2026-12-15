package com.boulangerie.notifications.internal;

import com.boulangerie.notifications.NotificationFeed;
import com.boulangerie.notifications.NotificationStore;
import com.boulangerie.notifications.NotificationViewer;
import com.boulangerie.notifications.model.Notification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Magasin de notifications en base (PostgreSQL) : survit aux redémarrages et est partagé par toutes les instances.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class JpaNotificationStore implements NotificationStore, NotificationFeed {

    /** Nombre maximal de notifications renvoyées par une lecture (les plus récentes). */
    static final int LIMITE_LISTE = 200;
    /** Nombre maximal de notifications relayées par passage du relais. */
    static final int LIMITE_RELAIS = 500;
    static final int LONGUEUR_MESSAGE_MAX = Notification.MAX_MESSAGE_LENGTH;

    private final NotificationJpaRepository repository;

    @Value("${boulangerie.notifications.retention-days:30}")
    private int retentionJours = 30;

    // ---- NotificationStore ------------------------------------------------------------------------------

    /** Appelé après le commit de l'opération métier : nouvelle transaction obligatoire. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void add(Notification notification) {
        NotificationEntity entity = new NotificationEntity();
        entity.setId(notification.getId());
        entity.setType(notification.getType());
        entity.setMessage(notification.getMessage());
        entity.setMontant(notification.getMontant());
        entity.setCreatedAt(notification.getCreatedAt());
        entity.setAudience(new HashSet<>(notification.getAudience()));
        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> findAll(NotificationViewer viewer, boolean unreadOnly) {
        if (viewer.roles().isEmpty()) {
            return List.of();
        }
        PageRequest page = PageRequest.of(0, LIMITE_LISTE);
        List<NotificationEntity> entities = unreadOnly
                ? repository.findVisiblesNonLues(viewer.roles(), viewer.username(), page)
                : repository.findVisibles(viewer.roles(), page);
        return versDomaine(entities, viewer.username());
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnread(NotificationViewer viewer) {
        return viewer.roles().isEmpty() ? 0 : repository.countNonLues(viewer.roles(), viewer.username());
    }

    @Override
    @Transactional
    public Optional<Notification> markAsRead(String id, NotificationViewer viewer) {
        if (viewer.roles().isEmpty()) {
            return Optional.empty();
        }
        Optional<NotificationEntity> trouvee = repository.findVisibleById(id, viewer.roles());
        trouvee.ifPresent(n -> repository.marquerLue(n.getId(), viewer.username()));
        return trouvee.map(n -> versDomaine(n, viewer.username()));
    }

    @Override
    @Transactional
    public void markAllAsRead(NotificationViewer viewer) {
        if (!viewer.roles().isEmpty()) {
            repository.marquerToutesLues(viewer.roles(), viewer.username());
        }
    }

    @Override
    @Transactional
    public void clear() {
        repository.deleteAllInBatch();   // les lignes d'audience et de lecture partent en cascade (clés étrangères)
    }

    // ---- NotificationFeed ---------------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public long dernierSeq() {
        return repository.dernierSeq();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Entree> apres(long seq) {
        return repository.findApres(seq, PageRequest.of(0, LIMITE_RELAIS)).stream()
                .map(e -> new Entree(e.getSeq(), versDomaine(e, null)))
                .toList();
    }

    // ---- rétention -----------------------------------------------------------------------------------------

    /** Chaque nuit : supprime les notifications plus anciennes que la durée de rétention (idempotent, sans verrou). */
    @Scheduled(cron = "${boulangerie.notifications.purge-cron:0 30 3 * * *}")
    @Transactional
    public void purger() {
        int supprimees = repository.supprimerAnterieuresA(Instant.now().minus(Duration.ofDays(retentionJours)));
        if (supprimees > 0) {
            log.info("{} notification(s) de plus de {} jours supprimée(s)", supprimees, retentionJours);
        }
    }

    // ---- conversions ----------------------------------------------------------------------------------------

    private List<Notification> versDomaine(List<NotificationEntity> entities, String username) {
        Set<String> lues = entities.isEmpty() || username == null
                ? Set.of()
                : new HashSet<>(repository.findIdsLus(username, entities.stream().map(NotificationEntity::getId).toList()));
        return entities.stream()
                .map(entity -> versDomaine(entity, lues.contains(entity.getId()) ? username : null))
                .toList();
    }

    private static Notification versDomaine(NotificationEntity e, String usernameLue) {
        Notification n = new Notification(e.getId(), e.getType(), e.getMessage(), e.getMontant(),
                e.getCreatedAt(), Set.copyOf(e.getAudience()));
        n.markAsReadBy(usernameLue);
        return n;
    }

}
