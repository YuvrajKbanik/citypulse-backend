# ==========================================
# Build Stage
# ==========================================
FROM maven:3.9.6-eclipse-temurin-17-jammy AS build
WORKDIR /app

# Copy pom.xml and resolve dependencies first for Docker caching
COPY pom.xml ./
RUN mvn dependency:go-offline -B

# Copy source code and build application
COPY src ./src
RUN mvn clean package -DskipTests -B

# ==========================================
# Production Runtime Stage
# ==========================================
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

# Create a dedicated non-root user and group
RUN groupadd -r citypulse && useradd -r -g citypulse citypulse

# Create uploads directory with appropriate permissions
RUN mkdir -p /app/uploads && chown -R citypulse:citypulse /app

# Copy executable jar from build stage
COPY --from=build --chown=citypulse:citypulse /app/target/*.jar /app/app.jar

# Switch to non-root user
USER citypulse:citypulse

# Render passes PORT dynamically at runtime
ENV PORT=8080
EXPOSE ${PORT}

# Run the application with optimized container memory settings
ENTRYPOINT ["sh", "-c", "exec java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom -jar /app/app.jar"]
