package com.example.rag.chat.document;

public record DocumentChunk(
        Long documentId,
        String tenantId,
        String source,
        String sourceType,
        Long productId,
        Long categoryId,
        Long skuId,
        String content,
        double score) {

    public DocumentChunk(String source, String content, double score) {
        this(null, null, source, "document", null, null, null, content, score);
    }

    public static DocumentChunk document(Long documentId, String source, String content, double score) {
        return new DocumentChunk(documentId, null, source, "document", null, null, null, content, score);
    }

    public static DocumentChunk image(Long documentId, String source, String content, double score) {
        return new DocumentChunk(documentId, null, source, "multimodal", null, null, null, content, score);
    }
}
