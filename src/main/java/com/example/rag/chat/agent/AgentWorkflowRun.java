package com.example.rag.chat.agent;

import java.util.List;

public record AgentWorkflowRun(
        String userId,
        String sessionId,
        String message,
        AgentWorkflowDecision decision,
        List<AgentToolExecution> executions) {
}
