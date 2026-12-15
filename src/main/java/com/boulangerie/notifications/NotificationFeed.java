package com.boulangerie.notifications;

import com.boulangerie.notifications.model.Notification;

import java.util.List;

/**
 * Flux ordonné des notifications enregistrées, lu par chaque instance pour relayer en WebSocket
 * celles créées par les autres instances.
 */
public interface NotificationFeed {

    /** Notification accompagnée de son numéro d'ordre (curseur). */
    record Entree(long seq, Notification notification) {
    }

    /** Dernier numéro d'ordre connu (0 si aucune notification) : point de départ d'une instance qui démarre. */
    long dernierSeq();

    /** Notifications dont le numéro d'ordre est strictement supérieur à {@code seq}, dans l'ordre. */
    List<Entree> apres(long seq);
}
