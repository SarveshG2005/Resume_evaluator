# ---- Build stage (builds the JAR inside Docker) ----
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /workspace

# Copy build files first for better Docker layer caching
COPY pom.xml .

# Resolve dependencies (keeps subsequent builds faster)
RUN mvn -DskipTests dependency:go-offline

# Copy sources and build
COPY src ./src
RUN mvn -DskipTests package

# ---- Runtime stage ----
FROM eclipse-temurin:17-jdk-jammy

RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/target/evaluator-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
