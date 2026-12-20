# One build for all the modules: the stage does not depend on MODULO, so the eight images share it.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
# The same build serves Java and Kotlin (kotlin-maven-plugin in the pom of Descontos).
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG MODULO
RUN addgroup -S balcao && adduser -S balcao -G balcao
ADD --chmod=644 --checksum=sha256:d05f6e36fac8db629263a6aaec2841cc934d064d7b19bfe38425b604b8b54926 https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v2.10.0/opentelemetry-javaagent.jar /opt/opentelemetry-javaagent.jar
WORKDIR /app
COPY --from=build /src/${MODULO}/target/*-exec.jar /app/app.jar
USER balcao
EXPOSE 8080
ENTRYPOINT ["java", "-javaagent:/opt/opentelemetry-javaagent.jar", "-XX:MaxRAMPercentage=50", "-jar", "/app/app.jar"]
