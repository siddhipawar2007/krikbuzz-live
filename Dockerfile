FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY backend ./backend
COPY frontend ./frontend
RUN mvn -f backend/pom.xml clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/backend/target/krikbuzz-live-1.0.0.jar app.jar
CMD ["java", "-jar", "app.jar"]