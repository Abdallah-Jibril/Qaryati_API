FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /build
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/*
COPY Backend/pom.xml Backend/mvnw Backend/
COPY Backend/.mvn/ Backend/.mvn/
COPY Backend/src/main/ Backend/src/main/
COPY Frontend/ Frontend/
WORKDIR /build/Backend
RUN sh ./mvnw --batch-mode --no-transfer-progress -Dmaven.test.skip=true package \
    && cp target/qaryati-api-*.jar /build/qaryati.jar

FROM eclipse-temurin:25-jre-noble
WORKDIR /app
COPY --from=build /build/qaryati.jar /app/qaryati.jar
USER 10001:10001
EXPOSE 8081
# Use an explicit Neon JDBC URL or assemble one from the private Render database settings.
ENTRYPOINT ["sh", "-c", "export DB_URL=\"${DB_URL:-jdbc:postgresql://${PGHOST:?Set DB_URL or PGHOST}:${PGPORT:-5432}/${PGDATABASE:?Set DB_URL or PGDATABASE}}\"; exec java -jar /app/qaryati.jar --server.port=\"${PORT:-8081}\""]
