package com.boulangerie.notifications;

import com.boulangerie.notifications.model.Notification;

import java.util.List;
import java.util.Optional;

public interface NotificationStore {

    void add(Notification notification);

    List<Notification> findAll(NotificationViewer viewer, boolean unreadOnly);

    long countUnread(NotificationViewer viewer);

    Optional<Notification> markAsRead(String id, NotificationViewer viewer);

    void markAllAsRead(NotificationViewer viewer);

    /** Vide le magasin pour tout le monde : réservé aux administrateurs et managers (voir le contrôleur). */
    void clear();
}
