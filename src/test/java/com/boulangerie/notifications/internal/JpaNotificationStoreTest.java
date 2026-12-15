package com.boulangerie.notifications.internal;

import com.boulangerie.notifications.NotificationViewer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JpaNotificationStoreTest {

    @Test
    void markingAsReadDoesNotReloadReadState() {
        NotificationJpaRepository repository = mock(NotificationJpaRepository.class);
        JpaNotificationStore store = new JpaNotificationStore(repository);
        NotificationViewer viewer = new NotificationViewer("user-1", Set.of("ADMIN"));
        NotificationEntity entity = new NotificationEntity();
        entity.setId("notification-1");
        entity.setType("VentePayee");
        entity.setMessage("Vente payée");
        entity.setCreatedAt(Instant.now());
        entity.setAudience(Set.of("ADMIN"));
        when(repository.findVisibleById("notification-1", viewer.roles())).thenReturn(Optional.of(entity));

        var result = store.markAsRead("notification-1", viewer);

        assertThat(result).hasValueSatisfying(notification ->
                assertThat(notification.isReadBy(viewer.username())).isTrue());
        verify(repository).marquerLue("notification-1", viewer.username());
        verify(repository, never()).findIdsLus(anyString(), anyCollection());
    }
}
