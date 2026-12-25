FROM node:22-alpine AS web
WORKDIR /src
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web/ ./
RUN npm run build

FROM eclipse-temurin:21-jdk AS backend
WORKDIR /src
COPY backend/ ./
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 retailviya && mkdir -p /data/storage && chown -R retailviya /data
WORKDIR /app
COPY --from=backend /src/build/libs/retailviya.jar ./
COPY --from=web /src/dist ./web
USER retailviya
ENV STATIC_DIR=/app/web STORAGE_DIR=/data/storage
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/retailviya.jar"]
