# Stage 1: Build source code với Maven & Eclipse Temurin 21
FROM maven:3.9.6-eclipse-temurin-21-alpine AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime image siêu nhẹ, chạy bằng user non-root
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S brainzone && adduser -S brainzone -G brainzone
USER brainzone
COPY --from=builder /app/target/*.jar app.jar

# Port nội bộ chuẩn theo DES-001
EXPOSE 8084

ENTRYPOINT ["java", "-XX:+UseZGC", "-jar", "app.jar"]