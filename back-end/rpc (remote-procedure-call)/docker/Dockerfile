# The three services and the simulator: MODULO picks the Maven module.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
COPY . .
# the Maven protobuf plugin generates the code of the .proto files during the build
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -pl ${MODULO} -am package -DskipTests \
    && mkdir -p /saida/extras \
    && cp ${MODULO}/target/${MODULO}-*.jar /saida/app.jar \
    && if [ -d ${MODULO}/scripts ]; then cp ${MODULO}/scripts/*.sh /saida/extras/ && chmod 755 /saida/extras/*.sh; fi

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 rotaviva && adduser -S -u 10001 -G rotaviva rotaviva
WORKDIR /app
COPY --from=build /saida/app.jar /app/app.jar
COPY --from=build /saida/extras/ /app/
USER rotaviva
EXPOSE 9090 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
