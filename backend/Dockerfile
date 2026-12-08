# Image du backend Spring Boot (MIGRATION_PLAN.md, phase 1).
# Construction : docker build -t interview-ai-backend backend/
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY interview-domain/pom.xml interview-domain/
COPY interview-application/pom.xml interview-application/
COPY interview-adapter-ai/pom.xml interview-adapter-ai/
COPY interview-adapter-firestore/pom.xml interview-adapter-firestore/
COPY interview-adapter-pdf/pom.xml interview-adapter-pdf/
COPY interview-adapter-rest/pom.xml interview-adapter-rest/
COPY interview-adapter-security/pom.xml interview-adapter-security/
COPY interview-bootstrap/pom.xml interview-bootstrap/
RUN mvn -B -q dependency:go-offline -DexcludeReactor=true || true
COPY . .
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --from=build /build/interview-bootstrap/target/interview-ai.jar app.jar
USER app
EXPOSE 8080
# Sonde de santé (§8.1) : le démarrage Spring Boot + Firestore prend quelques secondes.
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD curl -fsS http://127.0.0.1:8080/interview-ai/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
