FROM eclipse-temurin:25.0.3_9-jdk-alpine AS build

WORKDIR /app

COPY . .

RUN ./gradlew :server:buildFatJar --no-daemon

# Rename fat JAR
RUN cp server/build/libs/*.jar server/build/libs/server-fat.jar

FROM eclipse-temurin:25.0.3_9-jre-alpine

WORKDIR /app

COPY --from=build /app/server/build/libs/server-fat.jar ./server-fat.jar

EXPOSE 8080

CMD ["java", "-jar", "server-fat.jar"]