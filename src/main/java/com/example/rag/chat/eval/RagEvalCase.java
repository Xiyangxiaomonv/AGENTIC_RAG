package com.example.rag.chat.eval;

import java.util.List;

public record RagEvalCase(
        String id,
        String query,
        List<String> expectedSources,
        List<Long> expectedProductIds,
        List<String> mustMention) {
}
