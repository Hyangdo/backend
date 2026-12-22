# 빌드: JDK로 실행 가능한 jar를 만든다. 테스트는 CI와 로컬에서 따로 돌린다.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar \
    && find build/libs -name '*.jar' ! -name '*-plain.jar' -exec cp {} app.jar \;

# 실행: JRE만 담고 root가 아닌 사용자로 띄운다.
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 1001 hyangdo
COPY --from=build /app/app.jar app.jar
USER hyangdo
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
