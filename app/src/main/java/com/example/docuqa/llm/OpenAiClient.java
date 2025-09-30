package com.example.docuqa.llm;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.stream.Collectors;

@Component
@Primary
public class OpenAiClient implements LlmClient {
  private final String apiKey;
  private final String baseUrl;
  private final String model;
  private final int timeoutMs;

  public OpenAiClient(
          @Value("${app.llm.apiKey:}") String apiKey,
          @Value("${app.llm.baseUrl}") String baseUrl,
          @Value("${app.llm.model}") String model,
          @Value("${app.llm.timeoutMs:20000}") int timeoutMs
  ) {
    this.apiKey = apiKey;
    this.baseUrl = baseUrl.endsWith("/") ? (baseUrl + "v1") : baseUrl; // 兼容傳入結尾斜槓
    this.model = model;
    this.timeoutMs = timeoutMs;
  }

  @Override
  public String complete(String prompt) throws Exception {
    // 無 key 時走本地 stub，讓接口不會 500
    if (apiKey == null || apiKey.isBlank()) {
      int start = Math.max(0, prompt.length() - 400);
      return "[本地 Stub] 未配置 OPENAI_API_KEY，返回候選段落摘要：\n" + prompt.substring(start);
    }

    RequestConfig rc = RequestConfig.custom()
            .setConnectTimeout(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            .setResponseTimeout(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            .build();

    // ★ createSystem()：自動使用 JVM/系統代理（你在 PowerShell 設的 JAVA_TOOL_OPTIONS）
    try (CloseableHttpClient http = HttpClients.custom().setDefaultRequestConfig(rc).useSystemProperties().build()) {

      HttpPost post = new HttpPost(baseUrl + "/chat/completions");
      post.addHeader("Authorization", "Bearer " + apiKey);
      post.addHeader("Content-Type", "application/json");

      String body = "{"
              + "\"model\":\"" + escape(model) + "\","
              + "\"messages\":[{\"role\":\"user\",\"content\":" + jsonString(prompt) + "}],"
              + "\"temperature\":0.2"
              + "}";

      post.setEntity(new StringEntity(body, StandardCharsets.UTF_8));

      return http.execute(post, response -> {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(response.getEntity().getContent(), StandardCharsets.UTF_8))) {
          String s = br.lines().collect(Collectors.joining());
          // 粗暴但穩定地抓第一個 "content":"..."
//          System.out.println(s); // 調試時可打開
          int i = s.indexOf("\"content\"");
          if (i >= 0) {
            int startQuote = s.indexOf('"', i + 9);
            if (startQuote >= 0) {
              int endQuote = findStringEnd(s, startQuote + 1);
              if (endQuote > startQuote) {
                String raw = s.substring(startQuote + 1, endQuote);
                return unescape(raw);
              }
            }
          }
          return s; // 解析不到就回整個 JSON 方便排查
        }
      });
    }
  }

  private static String jsonString(String s) {
    return "\"" + escape(s) + "\"";
  }
  private static String escape(String s) {
    return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
  }
  private static String unescape(String s) {
    return s.replace("\\n", "\n").replace("\\r", "\r").replace("\\\"", "\"").replace("\\\\", "\\");
  }
  private static int findStringEnd(String s, int from) {
    boolean esc = false;
    for (int i = from; i < s.length(); i++) {
      char c = s.charAt(i);
      if (esc) { esc = false; continue; }
      if (c == '\\') { esc = true; continue; }
      if (c == '"') return i;
    }
    return -1;
  }
}