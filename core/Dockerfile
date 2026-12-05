# core 이미지. Gradle로 실행 가능한 jar를 만들고 JRE만 있는 이미지에서 실행한다.
# 빌드: infra/ 에서 `docker compose build core` (맥락은 core/ 폴더)
# 이미지 태그는 2026-12-05에 Docker Hub에서 확인했다. build.gradle의 jvmToolchain(21)과 맞춘다

FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /src
# 의존성을 먼저 받아 두면 코드만 바뀌었을 때 이 층을 다시 쓴다
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN ./gradlew dependencies --no-daemon -q > /dev/null
COPY src ./src
# 테스트는 CI가 돌린다. 이미지에서는 Testcontainers를 띄울 수 없다
RUN ./gradlew bootJar --no-daemon -x test && cp build/libs/core-*.jar app.jar

FROM eclipse-temurin:21.0.13.1_2-jre-noble
# GHCR 이 이 이미지를 저장소에 잇는다
LABEL org.opencontainers.image.source=https://github.com/sukangpunch/mini-erp-mes
# 게임 시계는 코드에서 Asia/Seoul로 센다(ClockConfig). 로그의 시각도 같게 맞춘다
ENV TZ=Asia/Seoul
WORKDIR /app
COPY --from=build /src/app.jar app.jar
# 기본 이미지에 있는 일반 사용자로 돌린다
USER ubuntu
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
