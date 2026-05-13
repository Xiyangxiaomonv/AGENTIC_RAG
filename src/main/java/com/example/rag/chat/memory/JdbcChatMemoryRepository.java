package com.example.rag.chat.memory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcChatMemoryRepository implements ChatMemoryRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcChatMemoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void save(String userId, String sessionId, String role, String content) {
        jdbcTemplate.update(
                "INSERT INTO chat_messages (user_id, session_id, role, content) VALUES (?, ?, ?, ?)",
                userId,
                sessionId,
                role,
                content);
    }

    @Override
    public List<ChatMemoryMessage> loadRecent(String userId, String sessionId, int maxMessages) {
        if (maxMessages <= 0) {
            return List.of();
        }

        List<ChatMemoryMessage> messages = jdbcTemplate.query(
                "SELECT role, content FROM chat_messages WHERE user_id = ? AND session_id = ? ORDER BY id DESC LIMIT ?",
                (resultSet, rowNum) -> new ChatMemoryMessage(
                        resultSet.getString("role"),
                        resultSet.getString("content")),
                userId,
                sessionId,
                maxMessages);

        List<ChatMemoryMessage> reversed = new ArrayList<>(messages);
        Collections.reverse(reversed);
        return reversed;
    }

    @Override
    public int cleanupExpiredMessages(int ttlDays) {
        if (ttlDays <= 0) {
            return 0;
        }
        // Delete messages older than ttlDays
        String sql = "DELETE FROM chat_messages WHERE created_at < NOW() - INTERVAL '1 day' * ?";
        return jdbcTemplate.update(sql, ttlDays);
    }

    @Override
    public List<ChatMemoryMessage> loadAllMessagesForSession(String userId, String sessionId) {
        List<ChatMemoryMessage> messages = jdbcTemplate.query(
                "SELECT role, content FROM chat_messages WHERE user_id = ? AND session_id = ? ORDER BY id ASC",
                (resultSet, rowNum) -> new ChatMemoryMessage(
                        resultSet.getString("role"),
                        resultSet.getString("content")),
                userId,
                sessionId);
        return messages;
    }
}
