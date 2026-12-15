package com.boulangerie.notifications;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import static com.boulangerie.notifications.NotificationBroadcaster.TOPIC_PREFIX;
import static com.boulangerie.notifications.NotificationBroadcaster.TOPIC_ROOT;

/**
 * Contrôle des frames STOMP envoyées par les clients :
 * <ul>
 *   <li>SUBSCRIBE sur {@code /topic/notifications/{ROLE}} : refusé si l'utilisateur n'a pas ce rôle
 *       (et l'ancien topic commun {@code /topic/notifications} n'existe plus) ;</li>
 *   <li>SEND vers {@code /topic/**} : toujours refusé, sinon n'importe quel client pourrait fabriquer
 *       des notifications pour d'autres rôles (le courtier simple relaie les messages clients).</li>
 * </ul>
 * Les messages émis par le serveur ne passent pas par ce canal.
 */
@Component
class NotificationSubscriptionInterceptor implements ChannelInterceptor {

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        String destination = accessor.getDestination();
        if (destination == null) {
            return message;
        }

        if (StompCommand.SEND.equals(accessor.getCommand()) && destination.startsWith("/topic")) {
            throw new AccessDeniedException("Publication interdite sur " + destination);
        }

        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand()) && destination.startsWith(TOPIC_ROOT)) {
            String role = destination.startsWith(TOPIC_PREFIX) ? destination.substring(TOPIC_PREFIX.length()) : "";
            if (!(accessor.getUser() instanceof Authentication authentication) || !possede(authentication, role)) {
                throw new AccessDeniedException("Abonnement refusé : " + destination);
            }
        }
        return message;
    }

    private static boolean possede(Authentication authentication, String role) {
        return !role.isBlank() && authentication.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }
}
