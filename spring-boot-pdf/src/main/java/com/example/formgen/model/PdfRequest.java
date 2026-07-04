package com.example.formgen.model;

import java.util.Map;

public record PdfRequest(String template, Map<String, Object> data) {}
