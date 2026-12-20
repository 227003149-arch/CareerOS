FROM maven:3.9-eclipse-temurin-21@sha256:99e61abcff91a9b1333463bd8451fb18495d6eba9250ac66a338b518f8278320 AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN --mount=type=cache,id=careeros-maven,target=/root/.m2/repository \
    mvn -B -ntp clean verify && cp target/careeros-*.jar /app.jar

FROM eclipse-temurin:21-jre-noble@sha256:db4cf61361c5cea7f09b6bbfecfc909f5be488e00f8fb03a17c4426df1e05a25
RUN groupadd --gid 10001 careeros && \
    useradd --uid 10001 --gid 10001 --no-create-home --shell /usr/sbin/nologin careeros && \
    install -d -o careeros -g careeros -m 0700 /data/resumes
WORKDIR /app
COPY --from=build --chmod=0444 /app.jar ./careeros.jar
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=100s --retries=6 \
    CMD curl --fail --silent --max-time 4 http://127.0.0.1:${PORT:-8080}/actuator/health > /dev/null || exit 1
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65","-Duser.home=/tmp","-Djava.awt.headless=true","-jar","careeros.jar"]
