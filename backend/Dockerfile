# Image du back PoolUp, construite par docker compose (contexte : dossier backend/).
# Étape 1 : compilation avec le wrapper Maven. Les tests sont sautés ici : ils tournent dans la CI
# et avec ./mvnw verify (ils ont besoin de Docker pour Testcontainers).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Dépendances d'abord : cette couche reste en cache tant que pom.xml ne change pas
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -ntp package -DskipTests && cp target/poolup-*.jar app.jar

# Étape 2 : exécution, avec seulement le JRE (image légère) et un utilisateur sans droits root
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S poolup && adduser -S poolup -G poolup
COPY --from=build /app/app.jar app.jar
USER poolup

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
