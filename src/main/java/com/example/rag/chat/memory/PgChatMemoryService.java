package com.example.rag.chat.memory;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class PgChatMemoryService implements ChatMemoryService {

    private final ChatMemoryRepository chatMemoryRepository;

    public PgChatMemoryService(ChatMemoryRepository chatMemoryRepository) {
        this.chatMemoryRepository = chatMemoryRepository;
    }

    @Override
    public void appendUserMessage(String userId, String sessionId, String message) {
        chatMemoryRepository.save(userId, sessionId, "USER", message);
    }

    @Override
    public void appendAssistantMessage(String userId, String sessionId, String message) {
        chatMemoryRepository.save(userId, sessionId, "ASSISTANT", message);
    }

    @Override
    public List<ChatMemoryMessage> loadRecentMessages(String userId, String sessionId, int maxMessages) {
        return chatMemoryRepository.loadRecent(userId, sessionId, maxMessages);
    }
}
