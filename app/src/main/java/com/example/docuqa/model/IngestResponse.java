package com.example.docuqa.model;

public record IngestResponse(String docId, String filename, long size, int chunks) {}
