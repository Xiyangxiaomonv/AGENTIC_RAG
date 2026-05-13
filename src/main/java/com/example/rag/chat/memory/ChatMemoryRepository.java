package com.example.rag.chat.memory;

import java.util.List;

public interface ChatMemoryRepository {

    void save(String userId, String sessionId, String role, String content);

    List<ChatMemoryMessage> loadRecent(String userId, String sessionId, int maxMessages);

    /**
     * Clean up expired messages based on TTL (time-to-live) days
     * @param ttlDays number of days to keep messages
     * @return number of deleted messages
     */
    int cleanupExpiredMessages(int ttlDays);

    /**
     * Load all messages for a session (for summarization)
     */
    List<ChatMemoryMessage> loadAllMessagesForSession(String userId, String sessionId);
}
