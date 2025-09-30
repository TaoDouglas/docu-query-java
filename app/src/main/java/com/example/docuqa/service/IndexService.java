package com.example.docuqa.service;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.cjk.CJKAnalyzer;
import org.apache.lucene.document.*;
import org.apache.lucene.index.*;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.*;
import org.apache.lucene.search.highlight.*;   // ★ 新增：高亮
import org.apache.lucene.search.similarities.BM25Similarity;
import org.apache.lucene.store.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@Service
public class IndexService implements AutoCloseable {
  private final Path indexDir;
  // 改成 CJK bigram 命中更合理
  private static final Analyzer analyzer = new CJKAnalyzer();
  private final Directory directory;

  public IndexService(@Value("${app.indexDir}") String indexDir) throws IOException {
    this.indexDir = Paths.get(indexDir);
    Files.createDirectories(this.indexDir);
    this.directory = FSDirectory.open(this.indexDir);
  }

  public void indexDocument(String docId, String filename, List<String> chunks) throws IOException {
    try (IndexWriter writer = new IndexWriter(
            directory,
            new IndexWriterConfig(analyzer)
                    .setOpenMode(IndexWriterConfig.OpenMode.CREATE_OR_APPEND)
                    .setSimilarity(new BM25Similarity()))) {

      // remove existing
      writer.deleteDocuments(new Term("docId", docId));

      // add chunks
      for (int i = 0; i < chunks.size(); i++) {
        Document d = new Document();
        d.add(new StringField("docId", docId, Field.Store.YES));
        d.add(new StoredField("filename", filename));
        d.add(new StoredField("chunkIndex_store", i));   // 你現有命名
        d.add(new TextField("text", chunks.get(i), Field.Store.YES));
        writer.addDocument(d);
      }
      writer.commit();
    }
  }

  public List<SearchHit> search(String question, int k) throws Exception {
    try (DirectoryReader reader = DirectoryReader.open(directory)) {
      IndexSearcher searcher = new IndexSearcher(reader);
      searcher.setSimilarity(new BM25Similarity());

      QueryParser parser = new QueryParser("text", analyzer);
      Query query = parser.parse(QueryParser.escape(question));
      TopDocs hits = searcher.search(query, Math.max(1, k));

      // ★ 高亮器：以 120 字左右的片段返回，命中詞用 <mark> 包住
      QueryScorer scorer = new QueryScorer(query, "text");
      Highlighter highlighter = new Highlighter(
              new SimpleHTMLFormatter("<mark>", "</mark>"), scorer);
      highlighter.setTextFragmenter(new SimpleSpanFragmenter(scorer, 120));

      List<SearchHit> results = new ArrayList<>();
      for (ScoreDoc sd : hits.scoreDocs) {
        Document d = searcher.doc(sd.doc);
        String full = d.get("text");
        String best = null;
        try {
          best = highlighter.getBestFragment(analyzer, "text", full);
        } catch (Exception ignore) {
          // 高亮失敗時走縮略
        }
        String preview = (best != null && !best.isBlank())
                ? best
                : abbreviate(full, 160); // 無法高亮時給個摘要

        results.add(new SearchHit(
                d.get("docId"),
                d.get("filename"),
                Integer.parseInt(d.get("chunkIndex_store")),
                preview,                 // ★ text 欄位里回傳高亮/摘要片段
                sd.score
        ));
      }
      return results;
    }
  }

  private static String abbreviate(String s, int n) {
    if (s == null) return "";
    return s.length() <= n ? s : s.substring(0, n) + "...";
  }

  public record SearchHit(String docId, String filename, int chunkIndex, String text, float score) {}

  @Override public void close() throws IOException { directory.close(); }
}