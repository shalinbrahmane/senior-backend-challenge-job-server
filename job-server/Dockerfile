# Multi-stage build for efficient image size
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

# Copy pom.xml and download dependencies (cached layer)
COPY pom.xml .
RUN mvn dependency:go-offline

# Copy source and build
COPY src ./src
RUN mvn clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:21-jre

WORKDIR /app

# Copy the fat JAR from builder stage
COPY --from=builder /app/target/job-server-1.0.0-fat.jar app.jar

EXPOSE 8080

# Run the application
CMD ["java", "-jar", "app.jar"]
