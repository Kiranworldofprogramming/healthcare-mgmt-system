FROM maven:3.9.4-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml ./
COPY src ./src
# The cache keeps finished downloads, so a retry after a dropped connection does not start over.
RUN --mount=type=cache,target=/root/.m2 mvn -B clean package -DskipTests

# Not the Alpine image: reading PDFs needs the font libraries that this one includes.
FROM eclipse-temurin:21-jre
RUN useradd --no-create-home --uid 1001 appuser
USER 1001
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
