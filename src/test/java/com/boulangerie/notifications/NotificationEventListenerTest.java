package com.boulangerie.notifications;

import com.boulangerie.notifications.dto.NotificationDto;
import com.boulangerie.notifications.model.Notification;
import com.boulangerie.shared.dto.MouvementCaisseEvent;
import com.boulangerie.shared.model.Notifiable;
import com.boulangerie.shared.model.SensMouvement;
import com.boulangerie.shared.model.TypeMouvement;
import com.boulangerie.shared.model.TypePaiement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class NotificationEventListenerTest {

    record VentePayeeEvent(String libelle, BigDecimal montant) implements Notifiable {
    }

    private NotificationStore store;
    private SimpMessagingTemplate template;
    private NotificationEventListener listener;

    @BeforeEach
    void setUp() {
        store = mock(NotificationStore.class);
        template = mock(SimpMessagingTemplate.class);
        listener = new NotificationEventListener(store, new NotificationBroadcaster(template));
    }

    @Test
    void persistsTheNotificationWithTheAudienceOfItsType() {
        listener.onNotifiable(new VentePayeeEvent("Vente #12", new BigDecimal("2500")));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(store).add(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo("VentePayee");
        assertThat(captor.getValue().getMessage()).isEqualTo("Vente #12");
        assertThat(captor.getValue().getAudience()).containsExactlyInAnyOrder("ADMIN", "MANAGER", "CAISSIER");
    }

    @Test
    void usesTheNotificationMessageWithoutChangingTheAccountingLabel() {
        MouvementCaisseEvent event = new MouvementCaisseEvent(
                1L,
                TypeMouvement.PAIEMENT,
                SensMouvement.ENTREE,
                TypePaiement.CASH,
                new BigDecimal("2500"),
                "Paiement vente #VENTE-000012",
                "Paiement d'une vente en boutique"
        );
        assertThat(event.libelle()).isEqualTo("Paiement vente #VENTE-000012");

        listener.onNotifiable(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(store).add(captor.capture());
        assertThat(captor.getValue().getMessage()).isEqualTo("Paiement d'une vente en boutique");
    }

    @Test
    void pushesToTheClientsOfThisInstanceAfterSaving() {
        listener.onNotifiable(new VentePayeeEvent("Vente #12", new BigDecimal("2500")));

        verify(template).convertAndSend(eq("/topic/notifications/CAISSIER"), any(NotificationDto.class));
    }

    @Test
    void aSavingFailure_doesNotPreventTheRealTimePush() {
        doThrow(new IllegalStateException("base indisponible")).when(store).add(any());

        listener.onNotifiable(new VentePayeeEvent("Vente #13", new BigDecimal("100")));

        verify(template).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }
}
