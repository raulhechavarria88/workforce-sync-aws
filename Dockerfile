# syntax=docker/dockerfile:1.7
# Builds either service from the multi-module project:
#   docker build --build-arg MODULE=employee-api -t employee-api .
#   docker build --build-arg MODULE=sync-worker  -t sync-worker .

FROM eclipse-temurin:21-jdk-noble AS build
ARG MODULE
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY workforce-domain/ workforce-domain/
COPY employee-api/ employee-api/
COPY sync-worker/ sync-worker/

RUN --mount=type=cache,target=/root/.m2 \
    test -n "${MODULE}" \
    && ./mvnw -B -q -pl "${MODULE}" -am package -DskipTests \
    && java -Djarmode=tools -jar "${MODULE}/target/${MODULE}.jar" extract --layers --launcher --destination /extracted

FROM eclipse-temurin:21-jre-noble
WORKDIR /app

RUN groupadd --system --gid 10001 app && useradd --system --uid 10001 --gid app --no-create-home app

COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./

USER 10001:10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
