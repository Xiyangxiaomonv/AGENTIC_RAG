package com.example.rag.chat.agent.eval;

import java.util.List;

public record AgentEvalCaseResult(
        String id,
        String query,
        boolean passed,
        String actualIntent,
        String actualWorkflowType,
        String actualRiskLevel,
        boolean actualHumanHandoff,
        List<String> actualTools,
        List<String> errors) {
}
