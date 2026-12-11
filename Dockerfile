FROM maven:3.9.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY backend/microservices/candidat/pom.xml pom.xml
COPY backend/microservices/candidat/.mvn .mvn
COPY backend/microservices/candidat/mvnw mvnw
COPY backend/microservices/candidat/src src

RUN chmod +x mvnw && ./mvnw -B -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/candidat-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
