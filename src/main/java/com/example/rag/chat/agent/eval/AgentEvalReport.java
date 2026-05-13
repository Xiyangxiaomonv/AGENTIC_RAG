package com.example.rag.chat.agent.eval;

import java.util.List;

public record AgentEvalReport(
        String generatedAt,
        String evalFile,
        int totalCases,
        double passRate,
        List<AgentEvalCaseResult> cases) {
}
