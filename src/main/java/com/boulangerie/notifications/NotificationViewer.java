package com.boulangerie.notifications;

import java.util.Set;

/** Qui consulte les notifications : son identifiant (claim {@code sub}) et ses rôles. */
public record NotificationViewer(String username, Set<String> roles) {
}
