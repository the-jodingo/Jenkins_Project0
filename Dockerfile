# Stage 1: build the WAR with Maven (tests run in the pipeline before this step)
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# Stage 2: run it on Tomcat 9 as a non-root user
FROM tomcat:9.0-jdk17-temurin
RUN rm -rf /usr/local/tomcat/webapps/* \
 && groupadd --system app \
 && useradd --system --gid app --home /usr/local/tomcat app \
 && chown -R app:app /usr/local/tomcat
COPY --from=build --chown=app:app /app/target/pizza-shop.war /usr/local/tomcat/webapps/ROOT.war
USER app
EXPOSE 8080
CMD ["catalina.sh", "run"]
