# Build context is the repository root.
FROM node:24.24-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM eclipse-temurin:21-jdk-noble AS backend
WORKDIR /backend
COPY backend/gradlew backend/settings.gradle backend/build.gradle ./
COPY backend/gradle ./gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY backend/src ./src
COPY --from=frontend /frontend/dist ./src/main/resources/static
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
RUN useradd --system --no-create-home devflow
COPY --from=backend /backend/build/libs/devflow-backend-0.0.1-SNAPSHOT.jar app.jar
USER devflow
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
