package com.example.rag.chat.api;

import java.util.List;

public record ChatResponse(String userId, String sessionId, String answer, List<ChatCitation> citations) {
}
