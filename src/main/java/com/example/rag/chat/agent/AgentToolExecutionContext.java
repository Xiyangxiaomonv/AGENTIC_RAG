package com.example.rag.chat.agent;

public record AgentToolExecutionContext(
        String userId,
        String sessionId,
        String message,
        AgentWorkflowType workflowType) {
}
