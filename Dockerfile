FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B verify

FROM eclipse-temurin:17-jre-alpine
LABEL org.opencontainers.image.source="https://github.com/SvetlichnyiNikita/MeteoFlow"
WORKDIR /app
RUN addgroup -S app && adduser -S -G app app
COPY --from=builder /build/target/meteoflow.jar meteoflow.jar
USER app
ENTRYPOINT ["java", "-jar", "meteoflow.jar"]
