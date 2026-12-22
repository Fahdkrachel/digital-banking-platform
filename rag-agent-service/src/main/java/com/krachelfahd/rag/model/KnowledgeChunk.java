package com.krachelfahd.rag.model;

public record KnowledgeChunk(String document, int page, String kind, String text, String imagePath) {}

