# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY pom.xml .
COPY src/ src/

RUN --mount=type=cache,target=/root/.m2 \
    mvn -B --no-transfer-progress -DskipTests package \
 && java -Djarmode=tools -jar target/*.jar extract --layers \
         --application-filename application.jar --destination extracted

FROM eclipse-temurin:21-jre
RUN apt-get update \
 && apt-get install -y --no-install-recommends fontconfig libfreetype6 fonts-dejavu-core \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system app \
 && useradd --system --gid app --home-dir /app app

WORKDIR /app

COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

RUN mkdir -p /app/uploads/images && chown -R app:app /app

USER app

ENV APP_UPLOAD_DIR=/app/uploads/images \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -Djava.awt.headless=true"

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "application.jar"]
