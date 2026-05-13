package com.example.rag.chat.agent;

import java.util.Set;

public interface AgentTool {

    String name();

    AgentRiskLevel riskLevel();

    Set<AgentWorkflowType> allowedWorkflows();

    default Set<String> requiredArguments() {
        return Set.of();
    }

    default Set<String> optionalArguments() {
        return Set.of();
    }

    AgentToolResult execute(AgentToolRequest request, AgentToolExecutionContext context);
}
