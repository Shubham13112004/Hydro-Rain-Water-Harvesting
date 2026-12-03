# =====================================================================
# HYDRO RAIN GUARD AI — Spring Boot backend
# Multi-stage build: Maven + JDK 17 to build, JRE 17 to run.
# =====================================================================
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
# Cache dependencies first (layer caching for faster rebuilds)
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
# Run as a non-root user
RUN groupadd -r app && useradd -r -g app app
COPY --from=build /build/target/hydro-rain-guard-backend-1.0.0.jar app.jar
RUN mkdir -p /app/data/reports /app/data/documents && chown -R app:app /app
USER app
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
