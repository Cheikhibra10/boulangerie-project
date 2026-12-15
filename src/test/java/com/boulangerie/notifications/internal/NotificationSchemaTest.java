package com.boulangerie.notifications.internal;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Garde-fou : les colonnes mappées par les entités de notification existent dans la migration V12
 * (Hibernate est en {@code ddl-auto=validate} : un écart empêcherait l'application de démarrer).
 */
class NotificationSchemaTest {

    private static final Path MIGRATION = Path.of(
            "src/main/resources/db/migration/V12__etat_partage_notifications_et_connexions.sql");

    private static String corpsDeLaTable(String sql, String table) {
        Matcher m = Pattern.compile("CREATE TABLE IF NOT EXISTS " + table + " \\((.*?)\\);", Pattern.DOTALL).matcher(sql);
        assertThat(m.find()).as("table %s dans la migration", table).isTrue();
        return m.group(1);
    }

    private static List<String> colonnes(Class<?> entite) {
        List<String> noms = new ArrayList<>();
        for (Field f : entite.getDeclaredFields()) {
            if (f.isAnnotationPresent(jakarta.persistence.ElementCollection.class)) {
                continue;   // colonnes de la table de collection, vérifiées à part
            }
            Column c = f.getAnnotation(Column.class);
            if (c != null && !c.name().isEmpty()) {
                noms.add(c.name());
            } else if (c != null || f.isAnnotationPresent(jakarta.persistence.Id.class)) {
                noms.add(f.getName());
            }
        }
        return noms;
    }

    @Test
    void notificationsTable_hasEveryMappedColumn() throws IOException {
        String sql = Files.readString(MIGRATION);
        String corps = corpsDeLaTable(sql, "notifications");

        assertThat(NotificationEntity.class.getAnnotation(Table.class).name()).isEqualTo("notifications");
        for (String colonne : colonnes(NotificationEntity.class)) {
            assertThat(corps).as("colonne %s", colonne).containsPattern("(?m)^\\s*" + colonne + "\\s");
        }
    }

    @Test
    void audienceTable_matchesTheElementCollection() throws Exception {
        String corps = corpsDeLaTable(Files.readString(MIGRATION), "notification_audience");
        Field audience = NotificationEntity.class.getDeclaredField("audience");

        assertThat(audience.getAnnotation(CollectionTable.class).name()).isEqualTo("notification_audience");
        assertThat(audience.getAnnotation(CollectionTable.class).joinColumns()[0].name()).isEqualTo("notification_id");
        assertThat(corps).contains("notification_id").contains("role");
    }

    @Test
    void lecturesTable_hasEveryMappedColumn() throws IOException {
        String corps = corpsDeLaTable(Files.readString(MIGRATION), "notification_lectures");

        assertThat(NotificationLectureEntity.class.getAnnotation(Table.class).name()).isEqualTo("notification_lectures");
        for (String colonne : colonnes(NotificationLectureEntity.class)) {
            assertThat(corps).as("colonne %s", colonne).contains(colonne);
        }
    }

    @Test
    void loginAttemptsTable_existsWithTheColumnsUsedByTheStore() throws IOException {
        String corps = corpsDeLaTable(Files.readString(MIGRATION), "login_attempts");

        assertThat(corps).contains("cle").contains("fenetre_debut").contains("tentatives");
    }
}
