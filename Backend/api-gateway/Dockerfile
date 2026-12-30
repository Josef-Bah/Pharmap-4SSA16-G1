# Image Docker de api-gateway (port 8080)
# Construction : docker build -t api-gateway .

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
COPY --from=build /build/target/api-gateway-0.0.1-SNAPSHOT.jar api-gateway.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "api-gateway.jar"]
