package com.example.rag.chat.api;

public record ChatRequest(String userId, String sessionId, String message) {
}
