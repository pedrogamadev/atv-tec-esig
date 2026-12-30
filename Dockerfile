# syntax=docker/dockerfile:1

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# O cache evita baixar todas as dependências a cada build
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp clean package

FROM tomcat:10.1-jre17-temurin
# Liga mais rápido em servidores pequenos, como o plano gratuito do Render
ENV JAVA_OPTS="-XX:TieredStopAtLevel=1"
# ROOT.war faz o Tomcat publicar a aplicação em "/"
COPY --from=build /app/target/gerenciador-tarefas.war /usr/local/tomcat/webapps/ROOT.war
EXPOSE 8080
