FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY settings.xml /root/.m2/settings.xml
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2/repository mvn dependency:go-offline -B
COPY src ./src
ARG BUILD_DATE
RUN --mount=type=cache,target=/root/.m2/repository mvn package -DskipTests -B

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/*
COPY --from=build /app/target/greenhouse-v2-1.0.0.jar app.jar
COPY libsherpa-onnx-jni.so /usr/lib/
COPY libsherpa-onnx-c-api.so /usr/lib/
COPY libsherpa-onnx-cxx-api.so /usr/lib/
COPY libonnxruntime.so /usr/lib/
RUN ldconfig && \
    groupadd -r greenhouse && \
    useradd -r -g greenhouse -d /app -s /sbin/nologin greenhouse && \
    chown -R greenhouse:greenhouse /app
USER greenhouse
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
