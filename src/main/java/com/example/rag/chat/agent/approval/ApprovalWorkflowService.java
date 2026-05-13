package com.example.rag.chat.agent.approval;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApprovalWorkflowService {

    private final JdbcTemplate jdbcTemplate;
    private final ApprovalStateMachine stateMachine;

    public ApprovalWorkflowService(JdbcTemplate jdbcTemplate, ApprovalStateMachine stateMachine) {
        this.jdbcTemplate = jdbcTemplate;
        this.stateMachine = stateMachine;
    }

    public Long createOrReuseOpenTicket(String userId, String sessionId, String reason, String summary) {
        var existing = jdbcTemplate.queryForList(
                """
                SELECT id
                FROM demo_human_handoff_tickets
                WHERE user_id = ?
                  AND session_id = ?
                  AND status NOT IN ('APPROVED', 'REJECTED', 'CANCELLED', 'CLOSED')
                ORDER BY id DESC
                LIMIT 1
                """,
                userId,
                sessionId);
        if (!existing.isEmpty()) {
            return ((Number) existing.get(0).get("id")).longValue();
        }
        String initialState = stateMachine.initialState();
        Long ticketId = jdbcTemplate.queryForObject(
                """
                INSERT INTO demo_human_handoff_tickets (user_id, session_id, reason, summary, status, approval_state, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                RETURNING id
                """,
                Long.class,
                userId,
                sessionId,
                reason,
                summary,
                initialState,
                initialState);
        recordTransition(ticketId, null, initialState, "system", "创建高危审批单");
        if (stateMachine.canTransition(initialState, "PENDING_REVIEW")) {
            transition(ticketId, "PENDING_REVIEW", "system", "进入人工审核队列");
        }
        return ticketId;
    }

    public ApprovalTicketView transition(Long ticketId, String targetState, String operator, String comment) {
        ApprovalTicketView current = getTicket(ticketId);
        String normalizedTarget = normalizeState(targetState);
        if (!stateMachine.canTransition(current.status(), normalizedTarget)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "审批状态不允许从 " + current.status() + " 流转到 " + normalizedTarget);
        }
        jdbcTemplate.update(
                """
                UPDATE demo_human_handoff_tickets
                SET status = ?, approval_state = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """,
                normalizedTarget,
                normalizedTarget,
                ticketId);
        recordTransition(ticketId, current.status(), normalizedTarget, safeOperator(operator), comment);
        return getTicket(ticketId);
    }

    public ApprovalTicketView getTicket(Long ticketId) {
        if (ticketId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ticketId must not be null");
        }
        List<ApprovalTicketView> tickets = jdbcTemplate.query(
                """
                SELECT id, user_id, session_id, reason, summary, status, created_at, updated_at
                FROM demo_human_handoff_tickets
                WHERE id = ?
                """,
                (rs, rowNum) -> {
                    String status = rs.getString("status");
                    return new ApprovalTicketView(
                            rs.getLong("id"),
                            rs.getString("user_id"),
                            rs.getString("session_id"),
                            rs.getString("reason"),
                            rs.getString("summary"),
                            status,
                            stateMachine.allowedNextStates(status),
                            toLocalDateTime(rs.getTimestamp("created_at")),
                            toLocalDateTime(rs.getTimestamp("updated_at")));
                },
                ticketId);
        if (tickets.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "审批单不存在");
        }
        return tickets.get(0);
    }

    public List<ApprovalTransitionView> listTransitions(Long ticketId) {
        getTicket(ticketId);
        return jdbcTemplate.query(
                """
                SELECT id, ticket_id, from_state, to_state, operator, comment, created_at
                FROM demo_approval_transitions
                WHERE ticket_id = ?
                ORDER BY id ASC
                """,
                (rs, rowNum) -> new ApprovalTransitionView(
                        rs.getLong("id"),
                        rs.getLong("ticket_id"),
                        rs.getString("from_state"),
                        rs.getString("to_state"),
                        rs.getString("operator"),
                        rs.getString("comment"),
                        toLocalDateTime(rs.getTimestamp("created_at"))),
                ticketId);
    }

    private void recordTransition(Long ticketId, String fromState, String toState, String operator, String comment) {
        jdbcTemplate.update(
                """
                INSERT INTO demo_approval_transitions (ticket_id, from_state, to_state, operator, comment)
                VALUES (?, ?, ?, ?, ?)
                """,
                ticketId,
                fromState,
                toState,
                safeOperator(operator),
                comment == null ? "" : comment);
    }

    private static String normalizeState(String state) {
        if (state == null || state.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetState must not be blank");
        }
        return state.trim().toUpperCase();
    }

    private static String safeOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}
