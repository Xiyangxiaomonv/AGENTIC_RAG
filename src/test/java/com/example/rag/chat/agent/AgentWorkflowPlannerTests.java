package com.example.rag.chat.agent;

import com.example.rag.chat.config.AgentProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentWorkflowPlannerTests {

    private final AgentWorkflowPlanner planner = new AgentWorkflowPlanner(new AgentProperties());

    @Test
    void decideShouldRouteOrderQueryFromConfig() {
        AgentWorkflowDecision decision = planner.decide("帮我查一下订单 OD202605130001 的物流");

        assertEquals(AgentIntent.ORDER_QUERY, decision.intent());
        assertEquals(AgentWorkflowType.ORDER_QUERY_WORKFLOW, decision.workflowType());
        assertEquals(AgentRiskLevel.LOW, decision.riskLevel());
    }

    @Test
    void decideShouldRouteRefundToHumanHandoffFromConfig() {
        AgentWorkflowDecision decision = planner.decide("我要退款并取消订单");

        assertEquals(AgentIntent.REFUND_OR_HIGH_RISK, decision.intent());
        assertEquals(AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW, decision.workflowType());
        assertEquals(AgentRiskLevel.HIGH, decision.riskLevel());
        assertTrue(decision.humanHandoff());
    }

    @Test
    void decideShouldRouteShoppingGuideFromConfig() {
        AgentWorkflowDecision decision = planner.decide("预算 300，帮我推荐一款适合通勤降噪的耳机，性价比高一点");

        assertEquals(AgentIntent.AI_SHOPPING_GUIDE, decision.intent());
        assertEquals(AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW, decision.workflowType());
        assertEquals(AgentRiskLevel.LOW, decision.riskLevel());
    }

    @Test
    void decideShouldKeepHighRiskPriorityBeforeShoppingGuide() {
        AgentWorkflowDecision decision = planner.decide("帮我推荐退款方案并取消订单");

        assertEquals(AgentIntent.REFUND_OR_HIGH_RISK, decision.intent());
        assertEquals(AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW, decision.workflowType());
    }

    @Test
    void decideShouldRouteHighRiskParaphraseToHumanHandoff() {
        AgentWorkflowDecision decision = planner.decide("这单不要发了，我不想买了");

        assertEquals(AgentIntent.REFUND_OR_HIGH_RISK, decision.intent());
        assertEquals(AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW, decision.workflowType());
        assertTrue(decision.humanHandoff());
    }

    @Test
    void decideShouldUseConfiguredDefaultWorkflow() {
        AgentWorkflowDecision decision = planner.decide("你好");

        assertEquals(AgentIntent.GENERAL_SUPPORT, decision.intent());
        assertEquals(AgentWorkflowType.GENERAL_SUPPORT_WORKFLOW, decision.workflowType());
    }
}
