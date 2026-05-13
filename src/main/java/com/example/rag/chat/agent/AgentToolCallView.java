package com.example.rag.chat.agent;

public record AgentToolCallView(
        String toolName,
        AgentRiskLevel riskLevel,
        String status,
        String summary) {
}
