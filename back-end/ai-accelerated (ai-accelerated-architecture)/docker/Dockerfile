# syntax=docker/dockerfile:1.7
# One Dockerfile for the three applications. MODULO is the Maven module: app, assistente or poc/rateio.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -q -B -pl ${MODULO} -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S sol && adduser -S sol -G sol
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*.jar /app/app.jar
USER sol
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
