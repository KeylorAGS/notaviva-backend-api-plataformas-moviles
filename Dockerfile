FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /build
COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY gradle ./gradle
COPY src ./src
RUN chmod +x gradlew
# La descarga de Gradle falla a veces (HTTP 504 de services.gradle.org). Se prueban dos orígenes y dos intentos en cada uno.
RUN set -e; \
    VERSION=$(sed -n 's#^distributionUrl=.*/gradle-\(.*\)-bin\.zip#\1#p' gradle/wrapper/gradle-wrapper.properties); \
    for BASE in https://services.gradle.org/distributions https://downloads.gradle.org/distributions; do \
      sed -i "s#^distributionUrl=.*#distributionUrl=${BASE}/gradle-${VERSION}-bin.zip#" gradle/wrapper/gradle-wrapper.properties; \
      for TRY in 1 2; do \
        if ./gradlew --no-daemon bootJar -x test; then cp build/libs/*.jar /build/app.jar; exit 0; fi; \
        echo "Intento $TRY con $BASE fallo; reintentando"; sleep 10; \
      done; \
    done; \
    exit 1

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN groupadd --system notaviva && useradd --system --gid notaviva notaviva
COPY --from=build --chown=notaviva:notaviva /build/app.jar /app/app.jar
USER notaviva
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=55.0 -XX:MaxMetaspaceSize=128m -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
