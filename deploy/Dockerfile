# syntax=docker/dockerfile:1
# Multi-stage build. Build context is the repository root:
#   docker build -t baseplate:dev -f deploy/Dockerfile .

# ---- Build stage -----------------------------------------------------------
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

# Copy the wrapper and pom first so dependency downloads are cached
# unless the pom changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline -DskipTests || true

COPY src/ src/
# Tests run in CI as their own step; the image build stays fast.
RUN ./mvnw -B -q package -DskipTests \
 && cp target/baseplate-*.jar /workspace/app.jar

# ---- Runtime stage ---------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Run as a non-root user; the Helm chart's securityContext enforces the same.
RUN addgroup -S app && adduser -S -G app -u 10001 app
COPY --from=build --chown=app:app /workspace/app.jar app.jar
USER 10001

EXPOSE 8080
# Size the heap from the container memory limit instead of host memory.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
