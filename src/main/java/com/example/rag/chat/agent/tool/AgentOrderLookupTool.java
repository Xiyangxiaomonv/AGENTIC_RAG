package com.example.rag.chat.agent.tool;

import com.example.rag.chat.agent.AgentRiskLevel;
import com.example.rag.chat.agent.AgentOrderNumberExtractor;
import com.example.rag.chat.agent.AgentTool;
import com.example.rag.chat.agent.AgentToolExecutionContext;
import com.example.rag.chat.agent.AgentToolRequest;
import com.example.rag.chat.agent.AgentToolResult;
import com.example.rag.chat.agent.AgentWorkflowType;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class AgentOrderLookupTool implements AgentTool {

    public static final String NAME = "order_lookup";

    private final JdbcTemplate jdbcTemplate;

    public AgentOrderLookupTool(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public AgentRiskLevel riskLevel() {
        return AgentRiskLevel.LOW;
    }

    @Override
    public Set<AgentWorkflowType> allowedWorkflows() {
        return Set.of(AgentWorkflowType.ORDER_QUERY_WORKFLOW);
    }

    @Override
    public Set<String> optionalArguments() {
        return Set.of("orderNo");
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request, AgentToolExecutionContext context) {
        String orderNo = request.getString("orderNo");
        if (orderNo == null || orderNo.isBlank()) {
            orderNo = AgentOrderNumberExtractor.extract(context.message());
        }
        if (orderNo == null || orderNo.isBlank()) {
            return AgentToolResult.failure("缺少订单号，无法查询 demo 订单");
        }

        String sql = """
                SELECT o.order_no, o.user_id, o.status, o.payment_status, o.total_amount,
                       s.carrier, s.tracking_no, s.shipment_status, s.last_event
                FROM demo_orders o
                LEFT JOIN demo_shipments s ON s.order_no = o.order_no
                WHERE o.order_no = ?
                  AND o.user_id = ?
                """;
        var rows = jdbcTemplate.queryForList(sql, orderNo, context.userId());
        if (rows.isEmpty()) {
            return AgentToolResult.failure("未找到当前用户可访问的 demo 订单");
        }
        Map<String, Object> order = rows.get(0);
        return AgentToolResult.success("已查询 demo 订单 " + orderNo + "，状态 " + order.get("status"), order);
    }

}
