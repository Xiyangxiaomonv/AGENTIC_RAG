package com.example.rag.chat.memory;

import java.util.List;

public interface ChatMemoryService {

    void appendUserMessage(String userId, String sessionId, String message);

    void appendAssistantMessage(String userId, String sessionId, String message);

    List<ChatMemoryMessage> loadRecentMessages(String userId, String sessionId, int maxMessages);
}
