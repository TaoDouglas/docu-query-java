package com.example.docuqa.model;

import java.util.List;

public record QaResponse(String answer, List<Source> sources, long latencyMs) {}
