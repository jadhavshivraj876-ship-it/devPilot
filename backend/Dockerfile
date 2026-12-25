# syntax=docker/dockerfile:1

FROM eclipse-temurin:23-jdk-jammy AS build
WORKDIR /build

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline -DskipTests

COPY src src
RUN ./mvnw -B package -DskipTests \
    && cp target/backend-0.0.1-SNAPSHOT.jar target/app.jar

FROM eclipse-temurin:23-jre-jammy
RUN groupadd --system app && useradd --system --gid app --no-create-home appuser
USER appuser
WORKDIR /app
COPY --from=build /build/target/app.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
