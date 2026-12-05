# ---------- Stage 1: build the app ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Copy only the build files first. Docker caches each step, so as long as
# pom.xml doesn't change, the slow "download all libraries" step is reused.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline

# Now the code. Tests are skipped here because they need Docker themselves;
# they run separately with ./mvnw test (and later in GitHub Actions).
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q package -DskipTests

# Split the jar into layers: libraries rarely change, our code changes often.
# Separate layers mean a code change only rebuilds and re-uploads a tiny layer.
RUN cp target/*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# ---------- Stage 2: the small image that actually runs ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Never run the app as root inside the container
RUN useradd --system --no-create-home appuser

COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER appuser
EXPOSE 8080

# Use up to 75% of the container's memory limit for Java
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "application.jar"]