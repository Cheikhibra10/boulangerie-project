# Déploiement

## Environnements

| Environnement | Finalité | Données | Accès |
| --- | --- | --- | --- |
| Local | Développement | PostgreSQL local | Développeurs |
| Test/CI | Tests automatisés | Testcontainers | GitHub Actions |
| Staging | Validation production-like | Données sanitisées | Équipe autorisée |
| Production | Exploitation réelle | Données financières/personnelles | Accès restreint |

## Runtime

| Composant | Technologie | Port | Dépendances |
| --- | --- | --- | --- |
| API | Java 21 / Spring Boot | 8080 | PostgreSQL, Keycloak, Cloudinary |
| PostgreSQL applicative | PostgreSQL 15+ | 5432 | Flyway |
| Keycloak | Keycloak 26 | 8080 dans l'image | Base Keycloak |
| PostgreSQL Keycloak | PostgreSQL 15+ | 5432 | Volume Render/local |

## Configuration

- Les secrets sont fournis par l'environnement ou la plateforme.
- `SPRING_PROFILES_ACTIVE=prod` désactive Swagger et les traces SQL.
- `CORS_ALLOWED_ORIGINS` contient les origines exactes du frontend.
- `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_SERVER_URL` et `KC_HOSTNAME` doivent désigner la même URL publique.
- `PORT` surchauffe le port HTTP pour les plateformes PaaS.
- `.env` ne doit jamais être committé.

## Build et livraison

1. Checkout du dépôt.
2. Compilation Java.
3. Tests unitaires, intégration et Testcontainers.
4. `BoulangerieModularityTest` et `ModuleDependencyCycleTest`.
5. Vérification des migrations Flyway.
6. Construction de l'image Docker.
7. Déploiement uniquement après une CI verte.
8. Vérification `GET /actuator/health`.

Le workflow GitHub Actions construit l'application à chaque push et pull request.

## Procédure de migration

1. Sauvegarder les bases `boulangerie` et `keycloak`.
2. Déployer la nouvelle version.
3. Vérifier les lignes de `flyway_schema_history`.
4. Vérifier `ddl-auto=validate`.
5. Exécuter les contrôles de santé et d'authentification.

Une migration appliquée ne doit jamais être modifiée. Toute correction crée un nouveau fichier `V{n+1}__description.sql`.

## Retour arrière

- Redéployer une version API précédente depuis Render.
- Ne pas utiliser une migration descendante.
- Conserver les migrations additives pour assurer la compatibilité temporaire.
- Restaurer une base uniquement dans une base distincte après validation.

## Docker

```dockerfile
FROM eclipse-temurin:21-jre
USER app
WORKDIR /app
COPY target/application.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
```

L'image réelle utilise un build multi-étapes et un utilisateur non privilégié.
