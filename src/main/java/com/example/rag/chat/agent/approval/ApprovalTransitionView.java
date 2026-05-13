package com.example.rag.chat.agent.approval;

import java.time.LocalDateTime;

public record ApprovalTransitionView(
        Long id,
        Long ticketId,
        String fromState,
        String toState,
        String operator,
        String comment,
        LocalDateTime createdAt) {
}
