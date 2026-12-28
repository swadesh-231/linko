FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
COPY src src
RUN ./gradlew --no-daemon --init-script gradle/mirror.init.gradle bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system linko
COPY --from=build /app/build/libs/*.jar app.jar
USER linko
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50"
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
