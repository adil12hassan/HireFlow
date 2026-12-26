FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 hireflow
COPY build/libs/*.jar app.jar
USER hireflow
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
