package com.example.docuqa.model;

import jakarta.validation.constraints.NotBlank;

public record QaRequest(@NotBlank String question, Integer k) {}
