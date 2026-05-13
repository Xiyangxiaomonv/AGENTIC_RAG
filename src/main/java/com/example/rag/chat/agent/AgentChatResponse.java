package com.example.rag.chat.agent;

import java.util.List;

public record AgentChatResponse(
        String userId,
        String sessionId,
        String answer,
        AgentIntent intent,
        AgentRiskLevel riskLevel,
        AgentWorkflowType workflowType,
        boolean humanHandoff,
        String promptVersion,
        List<AgentToolCallView> toolCalls) {
}
