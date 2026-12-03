# 1단계: 빌드 (JDK로 jar 만들기)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# 의존성 먼저 받기: 소스만 바뀌면 이 단계는 캐시를 재사용해서 빨라진다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null

COPY src src
RUN ./gradlew bootJar -x test --no-daemon

# 2단계: 실행 (JRE만 담아 이미지 크기 줄이기)
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-Xms128m", "-Xmx256m", "-jar", "app.jar"]