# syntax=docker/dockerfile:1
# One image per process, built from the same file: docker compose passes the Maven module in MODULO.

FROM eclipse-temurin:21-jdk AS construcao
ARG MODULO
WORKDIR /fonte
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    sed -i 's/\r$//' mvnw && chmod +x mvnw \
    && ./mvnw -B -q -pl "$MODULO" -am package -DskipTests \
    && cp "$MODULO"/target/"$MODULO"-*-exec.jar /app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 pulso
USER pulso
COPY --from=construcao /app.jar /app/app.jar
ENV TZ=America/Sao_Paulo
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
