FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .
COPY src src
COPY data data
RUN chmod +x mvnw && ./mvnw -B -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/bus-graph-pro-1.0.0.jar app.jar
COPY --from=build /src/data /app/data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
