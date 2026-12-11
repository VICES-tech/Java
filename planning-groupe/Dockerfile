# syntax=docker/dockerfile:1
# =====================================================================
# Image Docker de PlanIt, construite en deux étapes :
#   1. « construction » : Maven compile le code et fabrique le fichier .jar ;
#   2. « execution »    : une image légère qui contient seulement Java et ce .jar.
# Les tests ne sont pas relancés ici : GitHub Actions les passe à chaque envoi de code.
# =====================================================================

FROM maven:3.9-eclipse-temurin-21 AS construction
WORKDIR /source
# d'abord les dépendances seules : tant que pom.xml ne change pas, Docker les garde en cache
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -DskipTests package \
    && cp target/planning-groupe-*.jar /planit.jar

FROM eclipse-temurin:21-jre AS execution
# l'application ne tourne pas en administrateur (root), par sécurité
RUN useradd --system --uid 10001 --home-dir /app planit \
    && mkdir -p /app/data/fichiers \
    && chown -R planit:planit /app
WORKDIR /app
COPY --from=construction /planit.jar /app/planit.jar
USER planit
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:MaxRAMPercentage=50"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/planit.jar"]
