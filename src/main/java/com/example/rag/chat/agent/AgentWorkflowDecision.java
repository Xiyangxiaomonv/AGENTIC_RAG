package com.example.rag.chat.agent;

public record AgentWorkflowDecision(
        AgentIntent intent,
        AgentRiskLevel riskLevel,
        AgentWorkflowType workflowType,
        boolean humanHandoff) {
}
