# ---------- Build stage ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 只複製必要文件以最大化利用 Docker 層緩存
COPY gradlew ./
COPY gradle  ./gradle
COPY settings.gradle .
#COPY build.gradle .
COPY app/ app/

# 如需國內加速，可在這裡寫入阿里雲倉庫鏡像（可選）
# RUN sed -i 's/repository\/maven\.apache\.org/maven.aliyun.com/g' /workspace/app/build.gradle
# 处理换行符并赋可执行权限（避免 Windows CRLF 导致 gradlew 不能执行）
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
# 構建（跳測試可改 -x test）
RUN ./gradlew :app:clean :app:bootJar --no-daemon

# ---------- Runtime stage ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# 複製 Jar（如果你自定義了名字，改這一行）
COPY --from=build /workspace/app/build/libs/*.jar app.jar

# 典型運維環境變量（可由 docker run -e 覆蓋）
ENV JAVA_TOOL_OPTIONS="" \
    SERVER_PORT=8080 \
    APP_STORAGE_DIR=/data/storage \
    APP_INDEX_DIR=/data/index \
    LLM_ENABLED=true

# 健康檢查（簡單 GET /health）
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s --retries=5 \
  CMD wget -q -O - http://127.0.0.1:${SERVER_PORT}/health | grep -q "ok" || exit 1

EXPOSE 8080
VOLUME ["/data/storage", "/data/index"]

ENTRYPOINT ["sh","-c","java $JAVA_TOOL_OPTIONS -jar app.jar --server.port=${SERVER_PORT} --app.storageDir=${APP_STORAGE_DIR} --app.indexDir=${APP_INDEX_DIR} --app.llm.enabled=${LLM_ENABLED}"]
