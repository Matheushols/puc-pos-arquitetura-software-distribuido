# MODULO=. builds the application and MODULO=simulador the virtual buyers.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO=.
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -f ${MODULO}/pom.xml package -DskipTests \
    && mkdir -p /saida && cp ${MODULO}/target/*-SNAPSHOT.jar /saida/app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 martelo && adduser -S -u 10001 -G martelo martelo
WORKDIR /app
COPY --from=build /saida/app.jar /app/app.jar
USER martelo
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
