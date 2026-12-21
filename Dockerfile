FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY backend/pom.xml backend/pom.xml
COPY backend/src/ backend/src/
COPY frontend/templates/ frontend/templates/
COPY frontend/static/ frontend/static/
RUN mvn -B -ntp -f backend/pom.xml clean package \
    && cp backend/target/lunva-fashion-platform-*.jar /workspace/lunva.jar

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN groupadd --gid 10001 lunva \
    && useradd --uid 10001 --gid lunva --create-home lunva \
    && mkdir -p /app/uploads/products /app/uploads/receipts \
    && chown -R lunva:lunva /app/uploads
COPY --from=build /workspace/lunva.jar /app/lunva.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/lunva.jar"]
