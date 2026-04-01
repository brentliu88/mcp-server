FROM metersphere/alpine-openjdk17-jre:latest

WORKDIR /app

ENV MANAGEMENT_HEALTH_DISKSPACE_PATH=/tmp

COPY target/mcp-server-1.0.0-SNAPSHOT.jar /app/mcp-server.jar

EXPOSE 8080 8443

ENTRYPOINT ["java", "-jar", "/app/mcp-server.jar"]
