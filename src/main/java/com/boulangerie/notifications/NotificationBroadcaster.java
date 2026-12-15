package com.boulangerie.notifications;

import com.boulangerie.notifications.dto.NotificationDto;
import com.boulangerie.notifications.model.Notification;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Diffuse chaque notification sur un topic <b>par rôle</b> ({@code /topic/notifications/ADMIN}, …) :
 * un client ne peut s'abonner qu'aux topics des rôles qu'il possède (voir {@code NotificationSubscriptionInterceptor}).
 * <p>
 * Le courtier WebSocket est local à l'instance : une notification créée sur une autre instance arrive ici par le
 * {@link NotificationRelay}. Chaque notification n'est envoyée qu'<b>une seule fois</b> aux clients de l'instance,
 * qu'elle vienne de l'opération locale ou du relais.
 */
@Component
@RequiredArgsConstructor
public class NotificationBroadcaster {

    public static final String TOPIC_ROOT = "/topic/notifications";
    public static final String TOPIC_PREFIX = TOPIC_ROOT + "/";

    /** Nombre d'identifiants récents mémorisés pour éviter les doublons (borne la mémoire). */
    static final int MEMOIRE_MAX = 5_000;

    private final SimpMessagingTemplate messagingTemplate;

    private final Set<String> dejaDiffusees = Collections.synchronizedSet(Collections.newSetFromMap(
            new LinkedHashMap<String, Boolean>() {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                    return size() > MEMOIRE_MAX;
                }
            }));

    /** @return {@code true} si au moins une audience a été envoyée, {@code false} si tout était déjà diffusé */
    public boolean broadcast(Notification notification) {
        NotificationDto dto = NotificationDto.from(notification, null);
        boolean envoyee = false;
        for (String role : notification.getAudience()) {
            String cle = notification.getId() + ":" + role;
            synchronized (dejaDiffusees) {
                if (dejaDiffusees.contains(cle)) {
                    continue;
                }
                messagingTemplate.convertAndSend(TOPIC_PREFIX + role, dto);
                dejaDiffusees.add(cle);
                envoyee = true;
            }
        }
        return envoyee;
    }
}
