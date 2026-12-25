# The Fine Print: the web application with its document worker and text recognition for scans.
#   docker build -t the-fine-print .
# How to run it: docs/DEPLOYMENT.md. Base images are pinned by digest; Dependabot proposes updates.

FROM eclipse-temurin:21-jdk-noble@sha256:94b1944cddd1829ecf6adec6f7b0dd9eb8727320d91309cf053ee9429baf5630 AS build
WORKDIR /source
COPY . .
RUN sh ./gradlew :platform:app:bootJar :doc-worker:installDist --no-daemon --console=plain \
 && mkdir /out \
 && find platform/app/build/libs -name 'app-*.jar' ! -name '*-plain.jar' -exec cp {} /out/app.jar ';' \
 && test -s /out/app.jar \
 && cp -r doc-worker/build/install/doc-worker/lib /out/worker

FROM eclipse-temurin:21-jre-noble@sha256:24993b031606539deb2743c4623a63285995177fcabbf8f99378a241dddab5f7
# Fonts are for PDFs that name a font without including it.
RUN apt-get update \
 && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-eng tesseract-ocr-hin \
      fontconfig fonts-liberation fonts-lohit-deva \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --uid 10001 --no-create-home --home-dir /nonexistent --shell /usr/sbin/nologin fineprint
WORKDIR /app
COPY --from=build --chown=root:root /out/ /app/
ENV SERVER_ADDRESS=0.0.0.0 \
    FINEPRINT_WORKER_LIBRARIES=/app/worker \
    FINEPRINT_OCR_EXECUTABLE=/usr/bin/tesseract
USER 10001
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=3 \
  CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /actuator/health/readiness HTTP/1.0\\r\\nHost: localhost\\r\\n\\r\\n' >&3 && head -n 1 <&3 | grep -q ' 200'"]
# Less than half of the memory for the application: the rest is for worker processes and text recognition.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=40", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
