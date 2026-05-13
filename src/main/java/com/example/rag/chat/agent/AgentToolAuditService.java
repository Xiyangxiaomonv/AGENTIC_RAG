package com.example.rag.chat.agent;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AgentToolAuditService {

    private static final int MAX_SUMMARY_LENGTH = 2_000;

    private final JdbcTemplate jdbcTemplate;

    public AgentToolAuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void record(AgentToolExecution execution,
                       AgentToolRequest request,
                       AgentToolExecutionContext context,
                       long durationMs) {
        if (execution == null || context == null) {
            return;
        }
        jdbcTemplate.update(
                """
                INSERT INTO agent_tool_calls (
                    user_id, session_id, workflow_type, tool_name, risk_level,
                    request_summary, response_summary, status, duration_ms
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                context.userId(),
                context.sessionId(),
                context.workflowType().name(),
                execution.toolName(),
                execution.riskLevel().name(),
                truncate(request == null ? "{}" : String.valueOf(request.arguments())),
                truncate(execution.result().summary()),
                execution.result().success() ? "SUCCESS" : "FAILED",
                Math.max(durationMs, 0));
    }

    private static String truncate(String value) {
        if (value == null) {
            return "";
        }
        if (value.length() <= MAX_SUMMARY_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_SUMMARY_LENGTH) + "...";
    }
}
