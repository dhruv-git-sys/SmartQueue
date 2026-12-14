FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY gateway/pom.xml gateway/pom.xml
COPY services/order-service/pom.xml services/order-service/pom.xml
COPY services/product-service/pom.xml services/product-service/pom.xml
RUN mvn -q -N -DskipTests dependency:go-offline
COPY gateway/src gateway/src
RUN mvn -q -pl gateway -am -DskipTests package
FROM eclipse-temurin:21.0.8_9-jre-jammy
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /src/gateway/target/gateway-1.0.0.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=75","-jar","/app/app.jar"]
