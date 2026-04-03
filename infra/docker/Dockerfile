# Multi-stage build — Java 21 + Maven
FROM maven:3.9.6-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# Cache Maven dependencies
COPY pom.xml .
COPY verifier-core/pom.xml verifier-core/
COPY api-gateway/pom.xml api-gateway/
COPY dashboard/pom.xml dashboard/
COPY infra/pom.xml infra/

RUN mvn dependency:go-offline -pl api-gateway -am --no-transfer-progress -q

# Build
COPY verifier-core/src verifier-core/src
COPY api-gateway/src api-gateway/src

RUN mvn package -pl api-gateway -am --no-transfer-progress -DskipTests -q

# Runtime image
FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S eudi && adduser -S eudi -G eudi
USER eudi

WORKDIR /app

COPY --from=builder /build/api-gateway/target/api-gateway-*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", \
  "-XX:+UseZGC", \
  "-XX:MaxRAMPercentage=75", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
