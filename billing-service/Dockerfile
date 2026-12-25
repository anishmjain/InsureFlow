# Multi-stage. Build context is the repo root so the parent pom resolves.
#   docker compose --profile apps up --build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Copy poms first so dependency resolution is cached independently of sources.
COPY pom.xml .
COPY policy-service/pom.xml policy-service/
COPY billing-service/pom.xml billing-service/
RUN mvn -B -q -pl billing-service -am dependency:go-offline

COPY policy-service/src policy-service/src
COPY billing-service/src billing-service/src
RUN mvn -B -q -pl billing-service -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Do not run as root.
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /build/billing-service/target/billing-service-*.jar app.jar

EXPOSE 8082
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
