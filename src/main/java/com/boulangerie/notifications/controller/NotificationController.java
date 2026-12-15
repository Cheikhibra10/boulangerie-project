package com.boulangerie.notifications.controller;

import com.boulangerie.notifications.NotificationStore;
import com.boulangerie.notifications.NotificationViewer;
import com.boulangerie.notifications.dto.NotificationDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Notifications filtrées selon le rôle de l'utilisateur")
public class NotificationController {

    private final NotificationStore store;

    @GetMapping
    @Operation(summary = "Lister mes notifications (selon mon rôle)")
    public ResponseEntity<List<NotificationDto>> findAll(
            @RequestParam(name = "unreadOnly", defaultValue = "false") boolean unreadOnly,
            Authentication authentication
    ) {
        NotificationViewer viewer = viewerOf(authentication);
        List<NotificationDto> notifications = store.findAll(viewer, unreadOnly).stream()
                .map(n -> NotificationDto.from(n, viewer.username()))
                .toList();
        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Nombre de notifications non lues pour moi")
    public ResponseEntity<Map<String, Long>> unreadCount(Authentication authentication) {
        return ResponseEntity.ok(Map.of("count", store.countUnread(viewerOf(authentication))));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Marquer une notification comme lue (pour moi)")
    public ResponseEntity<NotificationDto> markAsRead(@PathVariable String id, Authentication authentication) {
        NotificationViewer viewer = viewerOf(authentication);
        return store.markAsRead(id, viewer)
                .map(n -> NotificationDto.from(n, viewer.username()))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Marquer toutes mes notifications comme lues")
    public ResponseEntity<Void> markAllAsRead(Authentication authentication) {
        store.markAllAsRead(viewerOf(authentication));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Vider toutes les notifications (administrateurs et managers)")
    public ResponseEntity<Void> clear() {
        store.clear();
        return ResponseEntity.noContent().build();
    }

    private static NotificationViewer viewerOf(Authentication authentication) {
        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .collect(Collectors.toUnmodifiableSet());
        String subject = authentication.getPrincipal() instanceof Jwt jwt
                ? jwt.getSubject()
                : authentication.getName();
        return new NotificationViewer(subject, roles);
    }
}
