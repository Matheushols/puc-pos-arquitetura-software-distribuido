# The four subgraphs: MODULO picks the Maven module.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -pl ${MODULO} -am package -DskipTests \
    && mkdir -p /saida && cp ${MODULO}/target/${MODULO}-*.jar /saida/app.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 garagem && adduser -S -u 10001 -G garagem garagem
WORKDIR /app
COPY --from=build /saida/app.jar /app/app.jar
USER garagem
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
