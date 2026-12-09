
# Etapa 1: Compilação
FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

# Copia primeiro o pom.xml para aproveitar o cache de dependências.
COPY pom.xml .

# Baixa as dependências antes de copiar o código.
RUN mvn dependency:go-offline

# Copia o código-fonte.
COPY vaijunto/src ./vaijunto/src

# Compila e empacota o projeto.
RUN mvn clean package -DskipTests

# Etapa 2: Execução
FROM eclipse-temurin:25-jre

WORKDIR /app

# Copia o JAR gerado na etapa de compilação.
COPY --from=build /app/target/vaijunto-server-1.0-SNAPSHOT.jar app.jar

# Inicia o servidor, repassando os argumentos recebidos.
ENTRYPOINT ["java", "-jar", "app.jar"]
