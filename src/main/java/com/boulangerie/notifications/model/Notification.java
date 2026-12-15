package com.boulangerie.notifications.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Notification métier. Elle n'est visible que des rôles de son {@code audience}, et l'état « lu »
 * est suivi par utilisateur (et non plus partagé par tous).
 */
public class Notification {

    public static final int MAX_MESSAGE_LENGTH = 1000;

    private final String id;
    private final String type;
    private final String message;
    private final BigDecimal montant;
    private final Instant createdAt;
    private final Set<String> audience;
    private final Set<String> readBy = ConcurrentHashMap.newKeySet();

    public Notification(String type, String message, BigDecimal montant, Set<String> audience) {
        this(UUID.randomUUID().toString(), type, message, montant, Instant.now(), audience);
    }

    /** Reconstitue une notification déjà enregistrée. */
    public Notification(String id, String type, String message, BigDecimal montant, Instant createdAt, Set<String> audience) {
        this.id = id;
        this.type = type;
        this.message = normalizeMessage(message);
        this.montant = montant;
        this.createdAt = createdAt;
        this.audience = Set.copyOf(audience);
    }

    public String getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Set<String> getAudience() {
        return audience;
    }

    public boolean isVisibleTo(Set<String> roles) {
        return roles.stream().anyMatch(audience::contains);
    }

    public boolean isReadBy(String username) {
        return username != null && readBy.contains(username);
    }

    public void markAsReadBy(String username) {
        if (username != null) {
            readBy.add(username);
        }
    }

    private static String normalizeMessage(String message) {
        if (message == null) {
            return "";
        }
        return message.length() <= MAX_MESSAGE_LENGTH
                ? message
                : message.substring(0, MAX_MESSAGE_LENGTH - 1) + "…";
    }
}
