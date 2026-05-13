package com.example.rag.chat.agent.approval;

public record ApprovalTransitionRequest(
        Long ticketId,
        String targetState,
        String operator,
        String comment) {
}
