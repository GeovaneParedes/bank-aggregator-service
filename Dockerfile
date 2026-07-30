# --- Estágio 1: Build ---
FROM maven:3.9.6-eclipse-temurin-21-alpine AS builder

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests

# --- Estágio 2: Runtime em Produção ---
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Security Hardening (Usuário não-root)
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser:appgroup

COPY --from=builder /app/build/bank-aggregator-service-1.0.0.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
