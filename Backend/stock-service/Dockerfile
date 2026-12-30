# Image Docker de stock-service (port 8083)
# Construction : docker build -t stock-service .

# ---------- Etape 1 : generer le .jar avec Maven (mvn package) ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
# Le cache garde les dependances Maven entre deux constructions
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q -DskipTests package

# ---------- Etape 2 : image finale, Java 17 et le .jar uniquement ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN mkdir -p /app/logs
COPY --from=build /build/target/stock-service-0.0.1-SNAPSHOT.jar stock-service.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "stock-service.jar"]
