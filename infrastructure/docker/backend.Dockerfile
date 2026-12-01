# syntax=docker/dockerfile:1
# Build context is the repository root (see docker-compose.yml: build.context: .)

# ---- build stage ---------------------------------------------------------------
# Uses the official Gradle image (Gradle + JDK 21 preinstalled) so the build does not
# depend on a committed gradlew/gradle-wrapper.jar — this repo ships build.gradle.kts
# only; run `gradle wrapper --gradle-version 8.10` once locally (or open in IntelliJ,
# which does this automatically) if you want a wrapper for local (non-Docker) builds.
FROM gradle:8.14-jdk21 AS build
WORKDIR /app
COPY backend/build.gradle.kts backend/settings.gradle.kts backend/gradle.properties backend/gradle.lockfile backend/buildscript-gradle.lockfile* ./
COPY backend/src ./src
RUN gradle bootJar --no-daemon -x test

# ---- runtime stage --------------------------------------------------------------
FROM eclipse-temurin:21-jre-jammy AS runtime
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system appgroup && useradd --system --create-home --gid appgroup appuser
WORKDIR /app
COPY --from=build /app/build/libs/smart-shymkent-backend.jar ./app.jar
RUN mkdir -p /app/data/attachments && chown -R appuser:appgroup /app
USER appuser
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=5 \
    CMD curl -fsS http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
