package com.example.rag.chat.agent.tool;

import com.example.rag.chat.agent.AgentRiskLevel;
import com.example.rag.chat.agent.AgentTool;
import com.example.rag.chat.agent.AgentToolExecutionContext;
import com.example.rag.chat.agent.AgentToolRequest;
import com.example.rag.chat.agent.AgentToolResult;
import com.example.rag.chat.agent.AgentWorkflowType;
import com.example.rag.chat.agent.approval.ApprovalWorkflowService;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AgentHumanHandoffTool implements AgentTool {

    public static final String NAME = "human_handoff";

    private final ApprovalWorkflowService approvalWorkflowService;

    public AgentHumanHandoffTool(ApprovalWorkflowService approvalWorkflowService) {
        this.approvalWorkflowService = approvalWorkflowService;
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
        return Set.of(AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW);
    }

    @Override
    public Set<String> requiredArguments() {
        return Set.of("reason");
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request, AgentToolExecutionContext context) {
        String reason = request.getString("reason");
        if (reason == null || reason.isBlank()) {
            reason = "识别为高危业务请求，按规则转人工审批";
        }
        String summary = "用户 " + context.userId() + " 发起高危请求：" + context.message();
        Long ticketId = approvalWorkflowService.createOrReuseOpenTicket(
                context.userId(),
                context.sessionId(),
                reason,
                summary);
        var ticket = approvalWorkflowService.getTicket(ticketId);
        return AgentToolResult.success("已创建或复用高危审批单 " + ticketId + "，当前状态 " + ticket.status(), Map.of(
                "ticketId", ticketId,
                "reason", ticket.reason(),
                "summary", ticket.summary(),
                "approvalState", ticket.status(),
                "allowedNextStates", ticket.allowedNextStates()));
    }
}
