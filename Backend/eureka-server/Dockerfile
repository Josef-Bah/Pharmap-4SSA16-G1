# syntax=docker/dockerfile:1

# ---------- Étape 1 : compiler le .jar (ni Java ni Maven à installer sur le PC) ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
# Le cache garde les dépendances Maven d'une construction à l'autre
RUN --mount=type=cache,id=pharmap-m2,target=/root/.m2,sharing=locked \
    mvn -B -ntp clean package -DskipTests

# ---------- Étape 2 : image finale, légère : Java (JRE) + le .jar ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
# Le service ne tourne pas en root
RUN addgroup -S pharmap && adduser -S pharmap -G pharmap && mkdir logs && chown pharmap:pharmap logs
COPY --from=build /build/target/*.jar app.jar
USER pharmap
EXPOSE 8761 8762
ENTRYPOINT ["java", "-jar", "app.jar"]
