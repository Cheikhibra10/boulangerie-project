package com.boulangerie.notifications.internal;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface NotificationJpaRepository extends JpaRepository<NotificationEntity, String> {

    // ---- lecture, filtrée par rôles (audience) -------------------------------------------------

    @Query("""
            SELECT DISTINCT n FROM NotificationEntity n
            JOIN n.audience a
            WHERE a IN :roles
            ORDER BY n.createdAt DESC, n.seq DESC
            """)
    List<NotificationEntity> findVisibles(@Param("roles") Collection<String> roles, Pageable pageable);

    @Query("""
            SELECT DISTINCT n FROM NotificationEntity n
            JOIN n.audience a
            WHERE a IN :roles
              AND NOT EXISTS (SELECT 1 FROM NotificationLectureEntity l
                              WHERE l.notificationId = n.id AND l.username = :username)
            ORDER BY n.createdAt DESC, n.seq DESC
            """)
    List<NotificationEntity> findVisiblesNonLues(@Param("roles") Collection<String> roles,
                                                 @Param("username") String username,
                                                 Pageable pageable);

    @Query("""
            SELECT COUNT(DISTINCT n) FROM NotificationEntity n
            JOIN n.audience a
            WHERE a IN :roles
              AND NOT EXISTS (SELECT 1 FROM NotificationLectureEntity l
                              WHERE l.notificationId = n.id AND l.username = :username)
            """)
    long countNonLues(@Param("roles") Collection<String> roles, @Param("username") String username);

    @Query("""
            SELECT DISTINCT n FROM NotificationEntity n
            JOIN n.audience a
            WHERE n.id = :id AND a IN :roles
            """)
    Optional<NotificationEntity> findVisibleById(@Param("id") String id, @Param("roles") Collection<String> roles);

    @Query("SELECT l.notificationId FROM NotificationLectureEntity l WHERE l.username = :username AND l.notificationId IN :ids")
    List<String> findIdsLus(@Param("username") String username, @Param("ids") Collection<String> ids);

    // ---- écriture de l'état « lu » (idempotente) ------------------------------------------------

    @Modifying
    @Query(value = "INSERT INTO notification_lectures (notification_id, username) VALUES (:id, :username) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    int marquerLue(@Param("id") String id, @Param("username") String username);

    @Modifying
    @Query(value = """
            INSERT INTO notification_lectures (notification_id, username)
            SELECT DISTINCT a.notification_id, CAST(:username AS VARCHAR)
            FROM notification_audience a
            WHERE a.role IN (:roles)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int marquerToutesLues(@Param("roles") Collection<String> roles, @Param("username") String username);

    // ---- diffusion entre instances et purge ------------------------------------------------------

    @Query("SELECT n FROM NotificationEntity n WHERE n.seq > :seq ORDER BY n.seq ASC")
    List<NotificationEntity> findApres(@Param("seq") long seq, Pageable pageable);

    @Query("SELECT COALESCE(MAX(n.seq), 0) FROM NotificationEntity n")
    long dernierSeq();

    @Modifying
    @Query("DELETE FROM NotificationEntity n WHERE n.createdAt < :limite")
    int supprimerAnterieuresA(@Param("limite") Instant limite);
}
