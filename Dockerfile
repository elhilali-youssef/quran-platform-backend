FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
ARG SERVICE
# Copy the full reactor; .dockerignore excludes frontend, docs, local data and build output.
COPY . .
RUN mvn -B -ntp -DskipTests -pl "${SERVICE}" -am package \
    && cp "${SERVICE}"/target/"${SERVICE}"-*.jar /workspace/app.jar

FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app && useradd --system --gid app --home-dir /app app \
    && mkdir -p /app /data/local-storage /data/quran-sources \
    && chown -R app:app /app /data
USER app
WORKDIR /app
COPY --from=build /workspace/app.jar /app/app.jar
ENV APP_STORAGE_LOCAL_PATH=/data/local-storage \
    APP_QURAN_WARSH_CACHE_DIR=/data/quran-sources
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
