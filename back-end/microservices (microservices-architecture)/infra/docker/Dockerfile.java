# Section 21.4: one Dockerfile for every Java module, chosen by the MODULO build argument.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULO
WORKDIR /src
# The poms first: the dependency layer is cached while only the code changes.
COPY pom.xml .
COPY trilha-plataforma/pom.xml trilha-plataforma/
COPY trilha-testes/pom.xml trilha-testes/
COPY gateway/pom.xml gateway/
COPY servico-catalogo/pom.xml servico-catalogo/
COPY servico-busca/pom.xml servico-busca/
COPY servico-assinaturas/pom.xml servico-assinaturas/
COPY servico-aprendizado/pom.xml servico-aprendizado/
COPY servico-avaliacoes/pom.xml servico-avaliacoes/
COPY servico-repasses/pom.xml servico-repasses/
COPY servico-notificacoes/pom.xml servico-notificacoes/
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -pl ${MODULO} -am dependency:go-offline -DexcludeArtifactIds=trilha-plataforma,trilha-testes || true
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -pl ${MODULO} -am package -Dmaven.test.skip=true \
    && cp ${MODULO}/target/*-exec.jar /app.jar

FROM eclipse-temurin:21-jre-alpine
# Section 12: the OpenTelemetry agent traces HTTP, JDBC, Kafka, MongoDB and Redis without code in the services.
ARG OTEL_AGENTE=2.11.0
ADD --chmod=644 https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v${OTEL_AGENTE}/opentelemetry-javaagent.jar /otel/opentelemetry-javaagent.jar
RUN addgroup -S trilha && adduser -S trilha -G trilha
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER trilha
ENV JAVA_TOOL_OPTIONS="-javaagent:/otel/opentelemetry-javaagent.jar" \
    OTEL_TRACES_EXPORTER=otlp OTEL_LOGS_EXPORTER=none OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf \
    LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
