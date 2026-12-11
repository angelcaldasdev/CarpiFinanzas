# ---------- Etapa 1: compilar el proyecto con Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS construccion
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -B -DskipTests clean package

# ---------- Etapa 2: imagen liviana solo con lo necesario para ejecutar ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=construccion /app/target/*.jar app.jar

# El plan gratuito tiene poca memoria: limitamos la JVM. Zona horaria de Lima.
ENV JAVA_TOOL_OPTIONS="-Xmx320m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Duser.timezone=America/Lima"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
