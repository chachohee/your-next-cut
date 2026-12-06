# API 서버 이미지 (architecture.md). 1단계 Oracle ARM 서버와 2단계 EC2에서 같은 이미지를 씀
# 빌드 단계: JDK로 jar를 만들고, 실행 단계에는 JRE와 jar만 남김 (이미지가 작고 컴파일러가 없음)
# 빌드 단계는 빌드하는 컴퓨터의 CPU(BUILDPLATFORM)에서 돌림: jar는 CPU와 상관없어서, ARM 서버용 이미지도 에뮬레이션 없이 빠르게 만듦
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# 의존성만 먼저 받아 두면 소스만 바뀔 때 이 층을 다시 쓰므로 빌드가 빨라짐
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
# 테스트는 CI(GitHub Actions)에서 이미 통과한 코드만 배포하므로 여기서는 건너뜀
RUN ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
# root가 아닌 사용자로 실행 (컨테이너가 뚫려도 권한을 줄임)
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /workspace/build/libs/app.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# 컨테이너 메모리 한도의 75%까지 힙으로 씀 (서버 메모리를 MySQL과 나눠 씀)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
