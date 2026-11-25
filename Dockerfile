# =============================================================================
# LUNVA 4.0 — Multi-Stage Production Dockerfile (Spring Boot 3.2 / Java 17+)
# =============================================================================

# Stage 1: Build executable JAR
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests package

# Stage 2: Minimal hardened runtime image
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Create non-root user and persistent upload directories
RUN addgroup -S lunva && adduser -S lunva -G lunva \
    && mkdir -p /app/uploads/products /app/uploads/receipts \
    && chown -R lunva:lunva /app

COPY --from=build /app/target/*.jar /app/app.jar
USER lunva

ENV SPRING_PROFILES_ACTIVE=prod
ENV PORT=8080
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -qO- http://localhost:${PORT}/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
