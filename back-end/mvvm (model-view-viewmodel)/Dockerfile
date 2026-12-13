FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
# The production profile builds the Vaadin frontend bundle into the jar (Node is downloaded by the plugin).
RUN mvn -q -B -Pproduction package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S plantao && adduser -S plantao -G plantao
WORKDIR /app
COPY --from=build /src/target/*.jar /app/app.jar
USER plantao
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
