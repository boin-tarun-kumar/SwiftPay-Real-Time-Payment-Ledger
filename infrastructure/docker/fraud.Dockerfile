FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY . .

RUN mvn clean package -pl fraud-detection-service -am -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=builder \
    /app/fraud-detection-service/target/fraud-detection-service-1.0.0.jar \
    fraud.jar

EXPOSE 8083

ENTRYPOINT ["java", "-jar", "fraud.jar"]
