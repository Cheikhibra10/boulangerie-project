package com.boulangerie.notifications;

import com.boulangerie.notifications.model.Notification;
import com.boulangerie.shared.model.Notifiable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class NotificationEventListener {

    private static final String EVENT_SUFFIX = "Event";

    private final NotificationStore store;
    private final NotificationBroadcaster broadcaster;

    public NotificationEventListener(NotificationStore store, NotificationBroadcaster broadcaster) {
        this.store = store;
        this.broadcaster = broadcaster;
    }

    /**
     * Après le commit de l'opération métier : enregistre la notification (partagée entre instances et conservée
     * au redémarrage) puis la pousse aux clients connectés à cette instance. Les autres instances la relaient
     * depuis la base. Une panne d'enregistrement n'empêche pas l'envoi en temps réel.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNotifiable(Notifiable event) {
        String type = deriveType(event);
        Notification notification = new Notification(
                type,
                event.notificationMessage(),
                event.montant(),
                NotificationAudience.rolesFor(type)
        );

        try {
            store.add(notification);
        } catch (RuntimeException e) {
            log.error("Notification {} non enregistrée (envoyée quand même en temps réel)", type, e);
        }
        broadcaster.broadcast(notification);
    }

    private String deriveType(Notifiable event) {
        String simpleName = event.getClass().getSimpleName();
        return simpleName.endsWith(EVENT_SUFFIX)
                ? simpleName.substring(0, simpleName.length() - EVENT_SUFFIX.length())
                : simpleName;
    }
}
