
# Etapa 1: Compilação
FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline

COPY vaijunto/src ./vaijunto/src

RUN mvn clean package -DskipTests

# Etapa 2: Execução
FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /app/target/vaijunto-server-1.0-SNAPSHOT.jar /app/app.jar

# O JAR permanece em /app, independentemente do diretório de execução.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
