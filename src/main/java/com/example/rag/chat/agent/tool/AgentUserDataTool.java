package com.example.rag.chat.agent.tool;

import com.example.rag.chat.agent.AgentRiskLevel;
import com.example.rag.chat.agent.AgentTool;
import com.example.rag.chat.agent.AgentToolExecutionContext;
import com.example.rag.chat.agent.AgentToolRequest;
import com.example.rag.chat.agent.AgentToolResult;
import com.example.rag.chat.agent.AgentWorkflowType;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class AgentUserDataTool implements AgentTool {

    public static final String NAME = "user_data_lookup";

    private final JdbcTemplate jdbcTemplate;

    public AgentUserDataTool(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public AgentRiskLevel riskLevel() {
        return AgentRiskLevel.MEDIUM;
    }

    @Override
    public Set<AgentWorkflowType> allowedWorkflows() {
        return Set.of(AgentWorkflowType.USER_DATA_WORKFLOW);
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request, AgentToolExecutionContext context) {
        var rows = jdbcTemplate.queryForList(
                """
                SELECT user_id, display_name, masked_phone, member_level, default_city
                FROM demo_customers
                WHERE user_id = ?
                """,
                context.userId());
        if (rows.isEmpty()) {
            return AgentToolResult.failure("未找到当前用户的 demo 资料");
        }
        return AgentToolResult.success("已查询 demo 用户资料，敏感字段已脱敏", rows.get(0));
    }
}
