package com.example.docuqa.service;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class DocxTxtParser {
  public static String readAll(Path file) throws IOException {
    String name = file.getFileName().toString().toLowerCase();
    if (name.endsWith(".txt")) {
      return Files.readString(file, StandardCharsets.UTF_8);
    } else if (name.endsWith(".docx")) {
      try (InputStream in = Files.newInputStream(file); XWPFDocument doc = new XWPFDocument(in)) {
        StringBuilder sb = new StringBuilder();
        for (XWPFParagraph p : doc.getParagraphs()) {
          String t = p.getText();
          if (t != null && !t.isBlank()) sb.append(t).append("\n");
        }
        return sb.toString();
      }
    } else {
      throw new IllegalArgumentException("Only .docx or .txt supported in MVP");
    }
  }

  public static List<String> chunk(String text, int maxChars) {
    text = text.replace('\uFEFF', ' ').trim();
    String[] paras = text.split("\\n\\s*\\n"); // split by blank lines
    List<String> chunks = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    for (String para : paras) {
      String p = para.trim();
      if (p.isEmpty()) continue;
      if (cur.length() + p.length() + 1 <= maxChars) {
        if (cur.length() > 0) cur.append('\n');
        cur.append(p);
      } else {
        if (cur.length() > 0) { chunks.add(cur.toString()); cur.setLength(0); }
        if (p.length() <= maxChars) {
          cur.append(p);
        } else {
          // hard wrap overly long paragraphs
          for (int i = 0; i < p.length(); i += maxChars) {
            int end = Math.min(i + maxChars, p.length());
            chunks.add(p.substring(i, end));
          }
        }
      }
    }
    if (cur.length() > 0) chunks.add(cur.toString());
    return chunks;
  }
}
