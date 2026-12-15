package com.boulangerie.notifications;

import com.boulangerie.notifications.dto.NotificationDto;
import com.boulangerie.notifications.model.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class NotificationRelayTest {

    /** Base simulée : une liste de notifications numérotées, comme la colonne {@code seq}. */
    static class FakeFeed implements NotificationFeed {
        final List<Entree> lignes = new ArrayList<>();
        boolean enPanne;
        long dernierDemande = -1;

        void publier(long seq, Notification n) {
            lignes.add(new Entree(seq, n));
        }

        @Override
        public long dernierSeq() {
            return lignes.stream().mapToLong(Entree::seq).max().orElse(0);
        }

        @Override
        public List<Entree> apres(long seq) {
            if (enPanne) {
                throw new IllegalStateException("base indisponible");
            }
            dernierDemande = seq;
            return lignes.stream().filter(e -> e.seq() > seq).sorted((a, b) -> Long.compare(a.seq(), b.seq())).toList();
        }
    }

    private SimpMessagingTemplate template;
    private NotificationBroadcaster broadcaster;
    private FakeFeed feed;
    private NotificationRelay relay;

    @BeforeEach
    void setUp() {
        template = mock(SimpMessagingTemplate.class);
        broadcaster = new NotificationBroadcaster(template);
        feed = new FakeFeed();
        relay = new NotificationRelay(feed, broadcaster);
    }

    private static Notification notification(String type) {
        return new Notification(type, "m", BigDecimal.ONE, Set.of("ADMIN"));
    }

    private void relayerDepuisLeDemarrage() {
        relay.relayer();    // 1er passage : positionne le curseur, ne rejoue rien
    }

    @Test
    void aStartingInstance_doesNotReplayHistory() {
        feed.publier(1, notification("Ancienne1"));
        feed.publier(2, notification("Ancienne2"));

        relayerDepuisLeDemarrage();
        relay.relayer();

        verifyNoInteractions(template);
    }

    @Test
    void notificationsCreatedByAnotherInstance_areRelayedToLocalClients() {
        relayerDepuisLeDemarrage();
        feed.publier(1, notification("VenteAnnulee"));

        relay.relayer();

        verify(template, times(1)).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }

    @Test
    void aNotificationAlreadySentLocally_isNotSentTwice() {
        relayerDepuisLeDemarrage();
        Notification locale = notification("VentePayee");
        broadcaster.broadcast(locale);                // envoyée par l'instance qui l'a créée
        feed.publier(1, locale);                      // et retrouvée en base par le relais

        relay.relayer();
        relay.relayer();

        verify(template, times(1)).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }

    @Test
    void eachNotificationIsRelayedOnlyOnce_acrossManyPasses() {
        relayerDepuisLeDemarrage();
        feed.publier(1, notification("A"));
        feed.publier(2, notification("B"));

        relay.relayer();
        relay.relayer();
        relay.relayer();

        verify(template, times(2)).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }

    @Test
    void aTransactionThatCommitsLate_isStillRelayed() {
        relayerDepuisLeDemarrage();
        feed.publier(11, notification("Visible d'abord"));    // seq 11 validée avant seq 10
        relay.relayer();

        feed.publier(10, notification("Validée en retard")); // seq 10 apparaît ensuite, sous le curseur
        relay.relayer();

        verify(template, times(2)).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }

    @Test
    void theCursorStepsBackByTheOverlapEachPass() {
        feed.publier(500, notification("Ancienne"));
        relayerDepuisLeDemarrage();                           // curseur = 500
        relay.relayer();

        assertThat(feed.dernierDemande).isEqualTo(500 - NotificationRelay.CHEVAUCHEMENT);
    }

    @Test
    void aDatabaseFailure_isSwallowedAndRetriedOnTheNextPass() {
        relayerDepuisLeDemarrage();
        feed.publier(1, notification("A"));
        feed.enPanne = true;

        relay.relayer();                                      // ne doit pas lever d'exception

        feed.enPanne = false;
        relay.relayer();
        verify(template, times(1)).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }
}
