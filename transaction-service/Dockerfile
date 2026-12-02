# The JAR is built once by the CI server (mvn clean package) and copied in here.
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S bank && adduser -S bank -G bank
WORKDIR /app
COPY target/*.jar app.jar
USER bank
EXPOSE 8083
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8083/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
