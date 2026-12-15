package com.boulangerie.notifications.internal;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/** Notification enregistrée en base (table {@code notifications}). */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
class NotificationEntity {

    @Id
    @Column(length = 36)
    private String id;

    /** Numéro d'ordre attribué par la base ; sert de curseur pour relayer les notifications entre instances. */
    @Column(name = "seq", insertable = false, updatable = false)
    private Long seq;

    @Column(nullable = false, length = 80)
    private String type;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(precision = 15, scale = 2)
    private BigDecimal montant;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "notification_audience", joinColumns = @JoinColumn(name = "notification_id"))
    @Column(name = "role", nullable = false, length = 50)
    @BatchSize(size = 200)
    private Set<String> audience = new HashSet<>();
}
