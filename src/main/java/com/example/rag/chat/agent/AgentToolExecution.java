package com.example.rag.chat.agent;

public record AgentToolExecution(
        String toolName,
        AgentRiskLevel riskLevel,
        AgentToolResult result) {

    public AgentToolCallView toView() {
        return new AgentToolCallView(
                toolName,
                riskLevel,
                result.success() ? "SUCCESS" : "FAILED",
                result.summary());
    }
}
