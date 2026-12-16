FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -q -B -pl bloco-aplicacao -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S bloco && adduser -S bloco -G bloco
WORKDIR /app
# The repackaged (executable) jar carries the "exec" classifier; the plain jar is the module's Maven artifact.
COPY --from=build /src/bloco-aplicacao/target/*-exec.jar /app/app.jar
COPY docker/entrypoint.sh /app/entrypoint.sh
USER bloco
EXPOSE 8080
ENTRYPOINT ["/bin/sh", "/app/entrypoint.sh"]
