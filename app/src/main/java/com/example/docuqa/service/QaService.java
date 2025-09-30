package com.example.docuqa.service;

import com.example.docuqa.llm.LlmClient;
import com.example.docuqa.model.QaResponse;
import com.example.docuqa.model.Source;
import com.example.docuqa.service.IndexService.SearchHit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class QaService {
  private final IndexService indexService;
  private final LlmClient llmClient;

  // 可配置：最少查詢字數 / 默認 TopK
  @Value("${app.qa.minQueryLen:2}")
  private int minQueryLen;

  @Value("${app.qa.defaultTopK:5}")
  private int defaultTopK;

  // 可配置：是否啟用 LLM（沒額度時可置為 false）
  @Value("${app.llm.enabled:true}")
  private boolean llmEnabled;

  public QaService(IndexService indexService, LlmClient llmClient) {
    this.indexService = indexService;
    this.llmClient = llmClient;
  }

  /** 對外主入口（保持原簽名，Controller 無需改動） */
  public QaResponse answer(String question, int k) throws Exception {
    long t0 = System.currentTimeMillis();

    // —— 參數規範化 ——
    String q = question == null ? "" : question.trim();
    if (q.codePointCount(0, q.length()) < Math.max(1, minQueryLen)) {
      return new QaResponse("請至少輸入 " + Math.max(1, minQueryLen) + " 個字", List.of(), 0);
    }
    int topK = (k <= 0 ? Math.max(1, defaultTopK) : Math.max(1, k));

    // —— 檢索 ——（IndexService 已使用 CJKAnalyzer 並返回高亮/摘要片段）
    List<SearchHit> hits = indexService.search(q, topK);
    if (hits.isEmpty()) {
      return new QaResponse("無相關內容", List.of(), System.currentTimeMillis() - t0);
    }

    // —— 組 Prompt + 調用 LLM（帶兜底）——
    String prompt = buildPrompt(q, hits);
    String answer;
    if (llmEnabled) {
      try {
        answer = llmClient.complete(prompt);
      } catch (Exception e) {
        // 本地兜底：將命中片段拼接成簡要摘要，避免 500
        answer = localFallbackSummary(hits, "[本地摘要] LLM 不可用（" + e.getClass().getSimpleName() + "）");
      }
    } else {
      answer = localFallbackSummary(hits, "[本地摘要] 已關閉 LLM");
    }

    String citations = buildCitations(hits); // 新增方法
    if (citations != null && !citations.isBlank()) {
      answer = answer + "\n\n參考段落：\n" + citations;
    }

    // —— 構建返回：直接用檢索層的高亮/摘要片段作為 preview ——
    List<Source> sources = hits.stream()
            .map(h -> new Source(h.docId(), h.filename(), h.chunkIndex(), h.text()))
            .toList();

    long latency = System.currentTimeMillis() - t0;
    return new QaResponse(answer, sources, latency);
  }

  private String localFallbackSummary(List<SearchHit> hits, String prefix) {
    String concat = hits.stream().map(SearchHit::text).collect(Collectors.joining("\n"));
    if (concat.length() > 500) concat = concat.substring(0, 500) + "…";
    return prefix + "\n" + concat;
  }

  private String buildPrompt(String question, List<SearchHit> hits) {
    // 1) 總長度預算（字元數，含標題等）；2k 左右夠安全
    final int BUDGET = 2000;
    // 2) 每段最多放多少字（防單段過長）
    final int PER_CHUNK_LIMIT = 400;

    StringBuilder sb = new StringBuilder(2560);
    sb.append("你是一個嚴謹的文件問答助手。僅根據下列候選段落回答，若無相關資訊請回答：無相關內容。\n\n");
    sb.append("問題：").append(question).append("\n\n候選段落：\n");

    int i = 1;
    int remaining = BUDGET - sb.length();

    for (SearchHit h : hits) {
      // 3) 去掉高亮標籤與換行，做基礎清洗
      String t = h.text();
      if (t == null || t.isBlank()) continue;
      t = t.replaceAll("<[/]?mark>", "");      // 去掉 <mark>
      t = t.replace('\n', ' ').replace('\r', ' ');
      t = t.replaceAll("\\s+", " ").trim();
      if (t.isEmpty()) continue;

      // 4) 單段截斷
      if (t.length() > PER_CHUNK_LIMIT) {
        t = t.substring(0, PER_CHUNK_LIMIT) + "…";
      }

      String line = String.format("%d) [%s #%d] %s%n",
              i++, h.docId(), h.chunkIndex(), t);

      // 5) 超出總預算就停
      if (line.length() > remaining) break;

      sb.append(line);
      remaining -= line.length();
      if (remaining <= 0) break;
    }

    sb.append("\n回答（中文）：");
    return sb.toString();
  }

  private String buildCitations(List<SearchHit> hits) {
    StringBuilder sb = new StringBuilder();
    int i = 1;
    for (SearchHit h : hits) {
      sb.append(i++).append(") ")
              .append(h.filename() == null ? "unknown" : h.filename())
              .append(" #").append(h.chunkIndex()).append("\n");
    }
    return sb.toString();
  }

}