# The server on a host such as Render. Settings come from environment variables, never from this image.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY src src
RUN sh gradlew bootJar --no-daemon --console=plain && mv build/libs/todoapp-server-*[0-9].jar /app.jar

FROM eclipse-temurin:17-jre
RUN useradd --system app
WORKDIR /app
COPY --from=build /app.jar app.jar
USER app
# Small hosts give 512 MB and a slice of a CPU: one simple GC, and quick compiling for a faster start
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xss512k", "-jar", "app.jar"]
