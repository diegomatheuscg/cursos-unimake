FROM eclipse-temurin:21-jre-alpine

WORKDIR /app
VOLUME /tmp

COPY target/gestao-financeira-1.0-SNAPSHOT.jar app.jar

ENTRYPOINT ["java", "-jar", "/app/app.jar"]