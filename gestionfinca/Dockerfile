# ---------- Etapa 1: compilar el .jar ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Primero solo los archivos de Gradle: así Docker reutiliza las dependencias descargadas
# si solo cambia el código.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null

COPY src ./src
# Los tests se saltan aquí porque el test de arranque necesita la base de datos real.
RUN ./gradlew bootJar -x test --no-daemon

# ---------- Etapa 2: imagen liviana solo para ejecutar ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar

# Limita la memoria de Java al 75 % de lo que dé el hosting (los planes gratuitos dan 512 MB).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
