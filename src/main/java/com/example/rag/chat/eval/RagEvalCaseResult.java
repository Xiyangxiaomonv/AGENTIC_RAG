package com.example.rag.chat.eval;

import java.util.List;

public record RagEvalCaseResult(
        String id,
        String query,
        boolean hitAt3,
        boolean hitAt5,
        int firstRelevantRank,
        double reciprocalRank,
        List<RagEvalRetrievedItem> retrieved) {
}
