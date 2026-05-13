package com.example.rag.chat.agent;

public record AgentToolResult(
        boolean success,
        String summary,
        Object data) {

    public static AgentToolResult success(String summary, Object data) {
        return new AgentToolResult(true, summary, data);
    }

    public static AgentToolResult failure(String summary) {
        return new AgentToolResult(false, summary, null);
    }
}
