package com.example.rag.chat.agent.eval;

import java.util.List;

public record AgentEvalCase(
        String id,
        String query,
        String expectedIntent,
        String expectedWorkflowType,
        String expectedRiskLevel,
        boolean expectedHumanHandoff,
        List<String> expectedTools) {
}
