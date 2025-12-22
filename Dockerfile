# =============================
#   1) Builder Stage (Gradle 8 + Java 21)
# =============================
FROM gradle:8.7-jdk21 AS builder

WORKDIR /workspace
COPY . .
RUN gradle bootJar -x test --no-daemon

# =============================
#   2) Runtime Stage (Java 21)
# =============================
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

COPY --from=builder /workspace/build/libs/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
