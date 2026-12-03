# The relay and lobby for internet play (ADR 0028) as a container image; see packaging/build-relay.sh.
FROM eclipse-temurin:27-jdk@sha256:efb718e704212897cae823d91ac5cc9ce4597419c39449299faee2eadbc8294a AS build
# The kotlin script downloads the toolchain with curl. The toolchain compiles with its own JDK 25
# (bytecode 25), so this JDK only hosts the build.
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /workspace
COPY . .
# The relay has no Compose, so the toolchain's executable jar works here (unlike for the desktop app).
RUN --mount=type=cache,target=/root/.cache/JetBrains/Kotlin \
    ./kotlin package -m app-relay -f executable-jar \
    && cp build/tasks/_app-relay_executableJarJvm/app-relay-jvm-executable.jar /relay.jar

FROM eclipse-temurin:27-jre@sha256:3c6bf5a5c6d9365435904811c1909a6e34a6a10e9244a77443eebc9291d4f0c7
LABEL org.opencontainers.image.source="https://github.com/lion7/TankArena" \
      org.opencontainers.image.title="Tank Arena relay" \
      org.opencontainers.image.description="The relay and lobby for Tank Arena's internet play" \
      org.opencontainers.image.licenses="GPL-3.0-only"
COPY --from=build /relay.jar /app/relay.jar
# The image's own unprivileged user (ubuntu), by number so Kubernetes can check runAsNonRoot.
USER 1000
EXPOSE 47310
ENTRYPOINT ["java", "-jar", "/app/relay.jar"]
# Meant to run behind a TLS proxy (wss://); without one, run it with --port 47310 instead.
CMD ["--behind-proxy"]
