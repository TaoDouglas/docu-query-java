# docu-qa-java (MVP)

極簡版文件問答服務：上傳 **.docx / .txt** → Lucene (BM25) 檢索 → LLM 生成答案。無資料庫。

## 快速開始

```bash
# 1) 構建 Spring Boot 可執行 jar（在 repo 根目錄）
./gradlew :app:clean :app:bootJar

# 2) 啟動（預設產物名）
java -jar app/build/libs/app-0.1.0.jar

# 如你在 app/build.gradle 設置了：
# bootJar { archiveBaseName = 'docu-qa-java'; archiveVersion = '0.1.0' }
# 則啟動命令為：
# java -jar app/build/libs/docu-qa-java-0.1.0.jar

# 3) 打開 Swagger
# http://localhost:8080/swagger-ui.html
# ⚠️ 提示：請先調 /api/docs/ingest 上傳文檔，然後再調 /api/qa/query。
```

### API
- `POST /api/docs/ingest` (multipart) 上傳 .docx/.txt 並索引
- `POST /api/qa/query` JSON: `{ "question": "...", "k": 5 }` → `answer + sources`
- `DELETE /api/docs/{docId}` 刪文檔
- `GET /health` 健康檢查

### 配置
- `OPENAI_API_KEY`：若未配置，系統會用本地 stub 回覆（僅供測試）。
- `application.yaml` 可調整 `storageDir`、`indexDir`、模型與超時。

### 🧪 API（cURL 範例）
```bash
# 1) 上傳並建立索引

curl -F file=@data/examples/demo.txt http://localhost:8080/api/docs/ingest
# 返回示例：{"docId":"...","filename":"demo.txt","size":123,"chunks":2}

# 2) 提問（檢索→生成）
curl -X POST http://localhost:8080/api/qa/query \
  -H "Content-Type: application/json" \
  -d '{"question":"小綠色 是什麼？", "k": 5}'
# 返回：{"answer":"...","sources":[{"docId":"...","preview":"...<mark>小綠色</mark>..."}],"latencyMs":...}

# 3) 刪除文檔
curl -X DELETE http://localhost:8080/api/docs/<docId>

# 4) 健康檢查
curl http://localhost:8080/health
```

### 🤖 有 / 無 LLM 的行為
```
● 有 LLM（預設 app.llm.enabled=true 且配置了 Key）

  • answer 為模型生成的回覆

  • sources[] 返回命中片段（含 <mark> 高亮）與引用資訊

● 無 LLM（兩種情況）

  1 沒配置 OPENAI_API_KEY 或 app.llm.enabled=false

  2 連線/配額錯誤（例如 insufficient_quota）
    → 介面不會 500，answer 會顯示「[本地摘要] …」，同時仍返回 sources 供參考。
```

### 🌐 代理示例（需出網調 LLM 時）
```bash
  程式使用 HttpClients.createSystem()，會自動讀取 JVM/系統代理。
  以下示例僅在需要出網時使用；本地純檢索不需要。

# 1) Windows PowerShell（HTTP 代理）
     $env:JAVA_TOOL_OPTIONS='-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=7890 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=7890 -Djava.net.preferIPv4Stack=true'
     .\gradlew.bat :app:bootRun
     
# 2) Windows PowerShell（SOCKS5 代理）
     $env:JAVA_TOOL_OPTIONS='-DsocksProxyHost=127.0.0.1 -DsocksProxyPort=1080 -Djava.net.preferIPv4Stack=true'
     .\gradlew.bat :app:bootRun

# 3) macOS / Linux（HTTP 代理）
     export JAVA_TOOL_OPTIONS='-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=7890 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=7890 -Djava.net.preferIPv4Stack=true'
     ./gradlew :app:bootRun

# 4) 連通性自測（確保代理端口正確）
     # HTTP 代理
       $env:HTTPS_PROXY="http://127.0.0.1:7890"
       iwr https://api.openai.com/v1/models -Headers @{ "Authorization" = "Bearer $env:OPENAI_API_KEY" }

     # SOCKS5 代理
       $env:HTTPS_PROXY="socks5://127.0.0.1:1080"
       iwr https://api.openai.com/v1/models -Headers @{ "Authorization" = "Bearer $env:OPENAI_API_KEY" }

```

### Docker 方式
```bash
# 可選：若需要走代理訪問 OpenAI，把你的本機代理端口寫進來；不用代理就刪掉兩行 *_PROXY
       $env:OPENAI_API_KEY = '在這裡放你的key或留空'
       $pwd = (Get-Location).Path
       
       docker run --name docu-qa `
           -p 8080:8080 `
           -e OPENAI_API_KEY=$env:OPENAI_API_KEY `
           -e HTTP_PROXY=http://host.docker.internal:7897 `
           -e HTTPS_PROXY=http://host.docker.internal:7897 `
           -e TZ=Asia/Shanghai `
           -v "$pwd\storage:/app/storage" `
           -v "$pwd\index:/app/index" `
           docu-qa-java:0.1.0
```

### 後續
- 可替換/增加向量檢索（pgvector/Qdrant）
- 支援 PDF、前端聊天 UI、評估集等
