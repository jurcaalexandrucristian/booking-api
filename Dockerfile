# ---------------------------------------------------------------------------
# Build stage: compile and package the jar.
# Tests are not run here (they need Docker for Testcontainers); CI runs them.
# ---------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Download dependencies first, so this layer is cached until pom.xml changes
COPY pom.xml .
RUN mvn -B -ntp -q dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -q package -DskipTests \
    && cp target/*.jar application.jar

# Split the jar into layers: dependencies change rarely, application code often,
# so rebuilding after a code change only replaces the small top layer
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# ---------------------------------------------------------------------------
# Runtime stage: small JRE image, runs as a non-root user
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S spring && adduser -S spring -G spring
WORKDIR /application

COPY --from=build --chown=spring:spring /build/extracted/dependencies/ ./
COPY --from=build --chown=spring:spring /build/extracted/spring-boot-loader/ ./
COPY --from=build --chown=spring:spring /build/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=spring:spring /build/extracted/application/ ./

USER spring
EXPOSE 8080

# Size the heap from the container's memory limit; restart cleanly on OOM
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO /dev/null http://localhost:${PORT:-8080}/actuator/health/liveness || exit 1

ENTRYPOINT ["java", "-jar", "application.jar"]
