FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY common common
COPY producer producer
COPY worker worker
RUN mvn -B -pl worker -am package -DskipTests
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd -r -u 10001 jobflow
COPY --from=build /src/worker/target/worker-1.0.0.jar app.jar
USER 10001
EXPOSE 8081
ENTRYPOINT ["java","-jar","app.jar"]