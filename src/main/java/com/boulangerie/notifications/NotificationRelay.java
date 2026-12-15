package com.boulangerie.notifications;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/**
 * Relais entre instances. Le courtier WebSocket de chaque instance ne connaît que ses propres clients :
 * toutes les secondes, chaque instance lit en base les notifications nouvelles (curseur {@code seq}) et les pousse à
 * ses clients. Les notifications créées localement ont déjà été envoyées : le diffuseur les ignore (pas de doublon).
 * <p>
 * Le curseur recule de {@link #CHEVAUCHEMENT} numéros à chaque passage, car deux transactions peuvent valider dans
 * un ordre différent de leur numérotation ; les doublons éventuels sont éliminés par le diffuseur.
 */
@Slf4j
@Component
public class NotificationRelay {

    static final long CHEVAUCHEMENT = 100;

    private final NotificationFeed feed;
    private final NotificationBroadcaster broadcaster;

    private long curseur = -1;
    /** Numéros d'ordre déjà traités (tâche planifiée mono-thread : pas de synchronisation nécessaire). */
    private final Set<Long> vues = new HashSet<>();

    public NotificationRelay(NotificationFeed feed, NotificationBroadcaster broadcaster) {
        this.feed = feed;
        this.broadcaster = broadcaster;
    }

    @Scheduled(fixedDelayString = "${boulangerie.notifications.relay-interval-ms:1000}")
    public void relayer() {
        try {
            if (curseur < 0) {
                initialiser();
                return;
            }
            for (NotificationFeed.Entree entree : feed.apres(Math.max(0, curseur - CHEVAUCHEMENT))) {
                if (vues.add(entree.seq())) {
                    broadcaster.broadcast(entree.notification());   // ignorée si déjà envoyée par cette instance
                }
                curseur = Math.max(curseur, entree.seq());
            }
            vues.removeIf(seq -> seq < curseur - 2 * CHEVAUCHEMENT);
        } catch (RuntimeException e) {
            log.warn("Relais des notifications interrompu, nouvelle tentative au prochain passage : {}", e.getMessage());
        }
    }

    /**
     * Une instance qui démarre ne rejoue pas l'historique : ce qui existe déjà (y compris la fenêtre de chevauchement
     * que les passages suivants relisent) est marqué comme vu.
     */
    private void initialiser() {
        long dernier = feed.dernierSeq();
        feed.apres(Math.max(0, dernier - CHEVAUCHEMENT)).forEach(e -> vues.add(e.seq()));
        curseur = dernier;
    }
}
