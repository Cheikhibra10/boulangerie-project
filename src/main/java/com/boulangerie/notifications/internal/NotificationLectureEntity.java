package com.boulangerie.notifications.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

/** « Lu par » : une ligne par notification et par utilisateur. */
@Entity
@Table(name = "notification_lectures")
@IdClass(NotificationLectureEntity.Cle.class)
@Getter
@Setter
@NoArgsConstructor
class NotificationLectureEntity {

    @Id
    @Column(name = "notification_id", length = 36)
    private String notificationId;

    @Id
    @Column(name = "username", length = 100)
    private String username;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    static class Cle implements Serializable {
        private String notificationId;
        private String username;
    }
}
