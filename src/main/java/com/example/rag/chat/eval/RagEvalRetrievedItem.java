package com.example.rag.chat.eval;

public record RagEvalRetrievedItem(
        int rank,
        String source,
        String content,
        double score,
        boolean relevant) {
}
