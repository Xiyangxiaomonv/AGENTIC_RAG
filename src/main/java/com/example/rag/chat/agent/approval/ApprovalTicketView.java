package com.example.rag.chat.agent.approval;

import java.time.LocalDateTime;
import java.util.List;

public record ApprovalTicketView(
        Long ticketId,
        String userId,
        String sessionId,
        String reason,
        String summary,
        String status,
        List<String> allowedNextStates,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
