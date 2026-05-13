package com.example.rag.chat.eval;

import java.util.List;
import java.util.Map;

public record RagEvalReport(
        String generatedAt,
        String evalFile,
        int totalCases,
        double recallAt3,
        double recallAt5,
        double mrrAt5,
        Map<String, Object> config,
        List<RagEvalCaseResult> cases) {
}
