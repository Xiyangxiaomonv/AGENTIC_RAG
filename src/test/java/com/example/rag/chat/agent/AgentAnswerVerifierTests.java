package com.example.rag.chat.agent;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentAnswerVerifierTests {

    private final AgentAnswerVerifier verifier = new AgentAnswerVerifier();

    @Test
    void verifyShouldFallbackWhenHighRiskAnswerClaimsExecution() {
        AgentWorkflowDecision decision = new AgentWorkflowDecision(
                AgentIntent.REFUND_OR_HIGH_RISK,
                AgentRiskLevel.HIGH,
                AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW,
                true);

        String answer = verifier.verifyOrFallback(
                "已退款成功",
                decision,
                List.of(new AgentToolExecution("human_handoff", AgentRiskLevel.LOW, AgentToolResult.success("已创建 demo 转人工工单 1", null))));

        assertFalse(answer.contains("已退款成功"));
        assertTrue(answer.contains("人工"));
    }
}
