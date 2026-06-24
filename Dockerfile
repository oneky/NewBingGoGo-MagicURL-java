FROM gradle:8.0.2-jdk17 AS builder
WORKDIR /app
COPY build.gradle settings.gradle gradlew gradlew.bat ./
COPY gradle/ gradle/
COPY src/ src/
RUN gradle shadow --no-daemon

FROM eclipse-temurin:17-jre
RUN groupadd -r appuser && useradd -r -g appuser -s /sbin/nologin appuser
WORKDIR /app
COPY --from=builder /app/build/libs/NewBingGoGo-MagicURL-java-1.0-SNAPSHOT-all.jar app.jar
USER appuser
EXPOSE 80/tcp
ENTRYPOINT ["java","-jar","app.jar","80"]
