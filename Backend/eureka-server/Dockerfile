# syntax=docker/dockerfile:1

# ---------- Étape 1 : compilation du .jar (aucun JDK ni Maven requis sur la machine hôte) ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
# Le dépôt Maven est conservé en cache entre deux constructions
RUN --mount=type=cache,id=pharmap-m2,target=/root/.m2,sharing=locked \
    mvn -B -ntp clean package -DskipTests

# ---------- Étape 2 : image d'exécution légère (JRE seul) ----------
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
# Exécution sans privilèges root ; /app/logs est le point de montage du volume
RUN addgroup -S pharmap && adduser -S pharmap -G pharmap \
    && mkdir logs && chown pharmap:pharmap logs
COPY --from=build /build/target/*.jar app.jar
USER pharmap
EXPOSE 8763
ENTRYPOINT ["java", "-jar", "app.jar"]
