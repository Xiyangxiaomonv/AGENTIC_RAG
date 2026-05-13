package com.example.rag.chat.agent;

public record AgentChatRequest(
        String userId,
        String sessionId,
        String message) {
}
