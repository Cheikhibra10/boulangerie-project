package com.boulangerie.notifications.internal;

import com.boulangerie.administration.security.LoginAttemptStore;
import com.boulangerie.administration.security.LoginRateLimiter;
import com.boulangerie.notifications.NotificationFeed;
import com.boulangerie.notifications.NotificationRelay;
import com.boulangerie.notifications.NotificationBroadcaster;
import com.boulangerie.notifications.NotificationStore;
import com.boulangerie.notifications.NotificationViewer;
import com.boulangerie.notifications.dto.NotificationDto;
import com.boulangerie.notifications.model.Notification;
import com.boulangerie.shared.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Teste l'état partagé contre un vrai PostgreSQL (migrations Flyway V1 à V12 comprises) :
 * notifications persistées, compteurs de connexion atomiques et relais entre instances.
 * Nécessite Docker (Testcontainers), comme {@code SmokeTest}.
 */
@SpringBootTest
@Testcontainers
@Import(EtatPartageIntegrationTest.TestSecurityConfig.class)
class EtatPartageIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("boulangerie_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("keycloak.server-url", () -> "http://localhost:9095");
        registry.add("keycloak.realm", () -> "boulangerie-realm");
        registry.add("keycloak.client-id", () -> "boulangerie-api");
        registry.add("keycloak.client-secret", () -> "dummy-secret");
        registry.add("keycloak.admin.username", () -> "admin");
        registry.add("keycloak.admin.password", () -> "admin");
        registry.add("keycloak.admin.client-id", () -> "admin-cli");
        registry.add("keycloak.admin.client-secret", () -> "dummy-admin-secret");
        registry.add("spring.autoconfigure.exclude",
                () -> "org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration");
    }

    @TestConfiguration
    static class TestSecurityConfig {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none").claim("sub", "test")
                    .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(3600)).build();
        }
    }

    @Autowired NotificationStore store;
    @Autowired NotificationFeed feed;
    @Autowired JpaNotificationStore jpaStore;
    @Autowired LoginAttemptStore loginStore;
    @Autowired LoginRateLimiter limiter;
    @Autowired JdbcTemplate jdbc;

    private static final NotificationViewer ADMIN = new NotificationViewer("admin-1", Set.of("ADMIN"));
    private static final NotificationViewer CASHIER = new NotificationViewer("cashier-1", Set.of("CAISSIER"));
    private static final NotificationViewer CASHIER_2 = new NotificationViewer("cashier-2", Set.of("CAISSIER"));

    @BeforeEach
    void nettoyer() {
        store.clear();
        jdbc.update("DELETE FROM login_attempts");
    }

    private static Notification notification(String type, Set<String> audience) {
        return new Notification(type, "message " + type, new BigDecimal("1500.50"), audience);
    }

    // ---- notifications persistées ------------------------------------------------------------------

    @Test
    void aSavedNotification_isReadBackWithItsFieldsAndAudience() {
        Notification n = notification("VentePayee", Set.of("ADMIN", "CAISSIER"));
        store.add(n);

        List<Notification> lues = store.findAll(ADMIN, false);

        assertThat(lues).singleElement().satisfies(lue -> {
            assertThat(lue.getId()).isEqualTo(n.getId());
            assertThat(lue.getType()).isEqualTo("VentePayee");
            assertThat(lue.getMessage()).isEqualTo("message VentePayee");
            assertThat(lue.getMontant()).isEqualByComparingTo("1500.50");
            assertThat(lue.getAudience()).containsExactlyInAnyOrder("ADMIN", "CAISSIER");
            assertThat(lue.getCreatedAt()).isNotNull();
        });
    }

    @Test
    void visibilityFollowsTheRoles_andTheNewestComeFirst() throws InterruptedException {
        store.add(notification("Ancienne", Set.of("ADMIN", "CAISSIER")));
        Thread.sleep(5);
        store.add(notification("AdminSeulement", Set.of("ADMIN")));
        Thread.sleep(5);
        store.add(notification("Recente", Set.of("ADMIN", "CAISSIER")));

        assertThat(store.findAll(ADMIN, false)).extracting(Notification::getType)
                .containsExactly("Recente", "AdminSeulement", "Ancienne");
        assertThat(store.findAll(CASHIER, false)).extracting(Notification::getType)
                .containsExactly("Recente", "Ancienne");
        assertThat(store.findAll(new NotificationViewer("x", Set.of("GESTIONNAIRE_PRODUCTION")), false)).isEmpty();
    }

    @Test
    void readStateIsPerUser_andSurvivesAcrossReads() {
        Notification n = notification("VentePayee", Set.of("ADMIN", "CAISSIER"));
        store.add(n);

        store.markAsRead(n.getId(), CASHIER);
        store.markAsRead(n.getId(), CASHIER);            // idempotent

        assertThat(store.countUnread(CASHIER)).isZero();
        assertThat(store.countUnread(CASHIER_2)).isEqualTo(1);
        assertThat(store.countUnread(ADMIN)).isEqualTo(1);
        assertThat(store.findAll(CASHIER, true)).isEmpty();
        assertThat(store.findAll(CASHIER, false)).singleElement().extracting(x -> x.isReadBy("cashier-1")).isEqualTo(true);
        assertThat(store.findAll(CASHIER_2, false)).singleElement().extracting(x -> x.isReadBy("cashier-2")).isEqualTo(false);
    }

    @Test
    void cannotMarkAsReadAnInvisibleNotification() {
        Notification adminOnly = notification("Depense", Set.of("ADMIN"));
        store.add(adminOnly);

        assertThat(store.markAsRead(adminOnly.getId(), CASHIER)).isEmpty();
        assertThat(store.countUnread(ADMIN)).isEqualTo(1);
    }

    @Test
    void markAllAsRead_onlyTouchesWhatTheCallerCanSee() {
        store.add(notification("Caisse", Set.of("ADMIN", "CAISSIER")));
        store.add(notification("Depense", Set.of("ADMIN")));

        store.markAllAsRead(CASHIER);

        assertThat(store.countUnread(CASHIER)).isZero();
        assertThat(store.countUnread(ADMIN)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_lectures", Integer.class)).isEqualTo(1);
    }

    @Test
    void clearRemovesAudienceAndReadRowsToo() {
        Notification n = notification("Caisse", Set.of("ADMIN", "CAISSIER"));
        store.add(n);
        store.markAsRead(n.getId(), ADMIN);

        store.clear();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_audience", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification_lectures", Integer.class)).isZero();
    }

    @Test
    void listingIsLimitedToTheNewestTwoHundred() {
        for (int i = 0; i < JpaNotificationStore.LIMITE_LISTE + 5; i++) {
            store.add(notification("N" + i, Set.of("ADMIN")));
        }

        assertThat(store.findAll(ADMIN, false)).hasSize(JpaNotificationStore.LIMITE_LISTE);
        assertThat(store.countUnread(ADMIN)).isEqualTo(JpaNotificationStore.LIMITE_LISTE + 5);
    }

    @Test
    void aTooLongMessage_isTruncatedInsteadOfFailing() {
        store.add(new Notification("T", "x".repeat(2500), BigDecimal.ONE, Set.of("ADMIN")));

        assertThat(store.findAll(ADMIN, false)).singleElement()
                .satisfies(n -> assertThat(n.getMessage()).hasSize(JpaNotificationStore.LONGUEUR_MESSAGE_MAX));
    }

    @Test
    void retention_removesOnlyOldNotifications() {
        store.add(new Notification(java.util.UUID.randomUUID().toString(), "Vieille", "m", BigDecimal.ONE,
                Instant.now().minus(Duration.ofDays(40)), Set.of("ADMIN")));
        store.add(notification("Recente", Set.of("ADMIN")));

        jpaStore.purger();

        assertThat(store.findAll(ADMIN, false)).extracting(Notification::getType).containsExactly("Recente");
    }

    // ---- diffusion entre instances -------------------------------------------------------------------

    @Test
    void feed_numbersNotificationsInOrder() {
        long avant = feed.dernierSeq();
        store.add(notification("A", Set.of("ADMIN")));
        store.add(notification("B", Set.of("ADMIN")));

        List<NotificationFeed.Entree> nouvelles = feed.apres(avant);

        assertThat(nouvelles).extracting(e -> e.notification().getType()).containsExactly("A", "B");
        assertThat(nouvelles.get(0).seq()).isLessThan(nouvelles.get(1).seq());
        assertThat(feed.dernierSeq()).isEqualTo(nouvelles.get(1).seq());
    }

    @Test
    void aNotificationCreatedByAnotherInstance_reachesTheLocalWebSocketClients() {
        SimpMessagingTemplate template = mock(SimpMessagingTemplate.class);
        NotificationRelay relay = new NotificationRelay(feed, new NotificationBroadcaster(template));
        relay.relayer();                                   // démarrage : positionne le curseur

        store.add(notification("VenteAnnulee", Set.of("ADMIN")));   // écrite en base « par une autre instance »
        relay.relayer();

        verify(template).convertAndSend(eq("/topic/notifications/ADMIN"), any(NotificationDto.class));
    }

    // ---- limitation de connexion ----------------------------------------------------------------------

    @Test
    void attemptCounter_countsWithinTheWindow_andRestartsAfterIt() throws InterruptedException {
        Duration fenetre = Duration.ofSeconds(1);

        assertThat(loginStore.incrementer("cle-test", fenetre)).isEqualTo(1);
        assertThat(loginStore.incrementer("cle-test", fenetre)).isEqualTo(2);
        assertThat(loginStore.compter("cle-test", fenetre)).isEqualTo(2);

        Thread.sleep(1300);

        assertThat(loginStore.compter("cle-test", fenetre)).isZero();           // fenêtre expirée
        assertThat(loginStore.incrementer("cle-test", fenetre)).isEqualTo(1);   // le compteur repart de 1
    }

    @Test
    void attemptCounter_canBeClearedAndPurged() {
        loginStore.incrementer("a", Duration.ofMinutes(15));
        loginStore.incrementer("b", Duration.ofMinutes(15));

        loginStore.effacer("a");
        assertThat(loginStore.compter("a", Duration.ofMinutes(15))).isZero();
        assertThat(loginStore.compter("b", Duration.ofMinutes(15))).isEqualTo(1);

        assertThat(loginStore.purger(Duration.ZERO)).isGreaterThanOrEqualTo(1);
        assertThat(loginStore.compter("b", Duration.ofMinutes(15))).isZero();
    }

    @Test
    void attemptCounter_isAtomicUnderConcurrentFailures() throws Exception {
        int threads = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch depart = new CountDownLatch(1);
        List<java.util.concurrent.Future<?>> taches = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            taches.add(pool.submit(() -> {
                depart.await();
                loginStore.incrementer("concurrence", Duration.ofMinutes(15));
                return null;
            }));
        }
        depart.countDown();
        for (var t : taches) {
            t.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(loginStore.compter("concurrence", Duration.ofMinutes(15))).isEqualTo(threads);   // aucune tentative perdue
    }

    @Test
    void limiter_blocksTheAccountAfterFiveFailures_throughTheRealDatabase() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("awa@boulangerie.sn", "10.1.1." + i);
        }

        assertThatThrownBy(() -> limiter.checkAllowed("awa@boulangerie.sn", "10.9.9.9"))
                .isInstanceOf(RateLimitExceededException.class);

        limiter.recordSuccess("awa@boulangerie.sn", "10.9.9.9");
        limiter.checkAllowed("awa@boulangerie.sn", "10.9.9.9");   // débloqué par une connexion réussie
    }
}
