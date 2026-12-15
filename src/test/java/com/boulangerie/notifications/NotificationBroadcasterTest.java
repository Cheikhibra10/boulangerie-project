package com.boulangerie.notifications;

import com.boulangerie.notifications.dto.NotificationDto;
import com.boulangerie.notifications.model.Notification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class NotificationBroadcasterTest {

    private SimpMessagingTemplate template;
    private NotificationBroadcaster broadcaster;

    @BeforeEach
    void setUp() {
        template = mock(SimpMessagingTemplate.class);
        broadcaster = new NotificationBroadcaster(template);
    }

    private static Notification notification(String type, Set<String> audience) {
        return new Notification(type, "message", BigDecimal.TEN, audience);
    }

    @Test
    void sendsOnOneTopicPerRoleOfTheAudience() {
        Notification n = notification("VentePayee", Set.of("ADMIN", "CAISSIER"));

        assertThat(broadcaster.broadcast(n)).isTrue();

        verify(template).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
        verify(template).convertAndSend(eq("/topic/notifications/CAISSIER"), any(NotificationDto.class));
        verify(template, never()).convertAndSend(eq("/topic/notifications/MANAGER"), any(NotificationDto.class));
    }

    @Test
    void theSameNotificationIsOnlySentOnceOnThisInstance() {
        Notification n = notification("VentePayee", Set.of("ADMIN"));

        assertThat(broadcaster.broadcast(n)).isTrue();
        assertThat(broadcaster.broadcast(n)).isFalse();     // par exemple : déjà envoyée localement, puis revue par le relais

        verify(template, times(1)).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }

    @Test
    void broadcastCopiesAreNeverMarkedAsRead() {
        Notification n = notification("VentePayee", Set.of("ADMIN"));
        n.markAsReadBy("someone");

        broadcaster.broadcast(n);

        org.mockito.ArgumentCaptor<NotificationDto> captor = org.mockito.ArgumentCaptor.forClass(NotificationDto.class);
        verify(template).convertAndSend(eq("/topic/notifications/ADMIN"), captor.capture());
        assertThat(captor.getValue().read()).isFalse();
    }

    @Test
    void memoryOfAlreadySentNotificationsIsBounded() {
        Notification premiere = notification("T", Set.of("ADMIN"));
        broadcaster.broadcast(premiere);

        for (int i = 0; i < NotificationBroadcaster.MEMOIRE_MAX + 10; i++) {
            broadcaster.broadcast(notification("T" + i, Set.of("ADMIN")));
        }

        // la plus ancienne a été oubliée : elle serait renvoyée si elle revenait (la mémoire ne grossit pas sans fin)
        assertThat(broadcaster.broadcast(premiere)).isTrue();
    }
}
