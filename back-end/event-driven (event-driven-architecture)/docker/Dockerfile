# syntax=docker/dockerfile:1
# One image definition for every process: docker compose picks the Maven module through SERVICO.

# Stage 1: build with the Maven wrapper and JDK 21
FROM eclipse-temurin:21-jdk AS build
ARG SERVICO
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    sed -i 's/\r$//' mvnw && chmod +x mvnw \
    && ./mvnw -q -B -pl "${SERVICO}" -am package -DskipTests \
    && cp "${SERVICO}"/target/"${SERVICO}"-*-exec.jar /app.jar

# Stage 2: only the JRE, with an unprivileged user
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S volta && adduser -S volta -G volta
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER volta
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
