FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,id=pharmap-maven,target=/root/.m2 mvn -B -Dmaven.test.skip=true package

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S pharmap && adduser -S -G pharmap pharmap \
    && mkdir -p /opt/pharmap/data && chown -R pharmap:pharmap /opt/pharmap
COPY --from=build /workspace/target/*.jar /app/app.jar
USER pharmap
EXPOSE 8761 8762
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
