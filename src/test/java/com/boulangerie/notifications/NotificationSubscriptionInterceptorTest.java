package com.boulangerie.notifications;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationSubscriptionInterceptorTest {

    private final NotificationSubscriptionInterceptor interceptor = new NotificationSubscriptionInterceptor();

    private static Message<byte[]> frame(StompCommand command, String destination, String... roles) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("session-1");
        accessor.setDestination(destination);
        if (roles.length > 0) {
            accessor.setUser(new UsernamePasswordAuthenticationToken("user-1", "n/a",
                    Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList()));
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void userCanSubscribeToTheTopicOfOneOfHisRoles() {
        assertThatCode(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/notifications/CAISSIER", "CAISSIER"), null))
                .doesNotThrowAnyException();
    }

    @Test
    void userCannotSubscribeToAnotherRoleTopic() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/notifications/ADMIN", "CAISSIER"), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void legacyCommonTopicIsNoLongerAvailable() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/notifications", "ADMIN"), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void lookAlikeDestinationIsRefused() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/notificationsADMIN", "ADMIN"), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void anonymousSessionCannotSubscribe() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/topic/notifications/CAISSIER"), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void clientsCannotPublishOnTopics() {
        assertThatThrownBy(() -> interceptor.preSend(
                frame(StompCommand.SEND, "/topic/notifications/ADMIN", "ADMIN"), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void otherDestinationsAreLeftAlone() {
        assertThatCode(() -> interceptor.preSend(
                frame(StompCommand.SUBSCRIBE, "/user/queue/replies", "CAISSIER"), null))
                .doesNotThrowAnyException();
    }
}
