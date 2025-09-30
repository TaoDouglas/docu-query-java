package com.example.docuqa.llm;

public interface LlmClient {
  String complete(String prompt) throws Exception;
}
