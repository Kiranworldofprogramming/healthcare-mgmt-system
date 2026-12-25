FROM maven:3.9.4-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml ./
COPY src ./src
# The cache keeps finished downloads, so a retry after a dropped connection does not start over.
RUN --mount=type=cache,target=/root/.m2 mvn -B clean package -DskipTests

FROM amazoncorretto:21-alpine3.18
RUN adduser --no-create-home -u 1000 -D appuser
USER 1000
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
