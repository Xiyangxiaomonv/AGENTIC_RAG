package com.example.rag.chat.agent;

import com.example.rag.chat.config.AgentProperties;
import com.example.rag.chat.config.AgentProperties.ToolPolicyProperties;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentToolRegistryTests {

    @Test
    void executeShouldBlockToolOutsideAllowedWorkflow() {
        AgentToolRegistry registry = new AgentToolRegistry(new AgentProperties(), List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "query",
                AgentWorkflowType.ORDER_QUERY_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of("query", "耳机")), context, 0);

        assertFalse(execution.result().success());
        assertTrue(execution.result().summary().contains("不允许"));
    }

    @Test
    void executeShouldAllowToolByConfiguredPolicy() {
        AgentProperties properties = new AgentProperties();
        properties.setTools(Map.of(
                "product_stub_tool",
                new ToolPolicyProperties(true, AgentRiskLevel.LOW, List.of(AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW))));
        AgentToolRegistry registry = new AgentToolRegistry(properties, List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "预算 300 推荐耳机",
                AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of("query", "耳机")), context, 0);

        assertTrue(execution.result().success());
    }

    @Test
    void executeShouldBlockDisabledToolFromConfig() {
        AgentProperties properties = new AgentProperties();
        properties.setTools(Map.of(
                "product_stub_tool",
                new ToolPolicyProperties(false, AgentRiskLevel.LOW, List.of(AgentWorkflowType.PRODUCT_QA_WORKFLOW))));
        AgentToolRegistry registry = new AgentToolRegistry(properties, List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "query",
                AgentWorkflowType.PRODUCT_QA_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of("query", "耳机")), context, 0);

        assertFalse(execution.result().success());
        assertTrue(execution.result().summary().contains("禁用"));
    }

    @Test
    void executeShouldUseConfiguredRiskLevel() {
        AgentProperties properties = new AgentProperties();
        properties.setTools(Map.of(
                "product_stub_tool",
                new ToolPolicyProperties(true, AgentRiskLevel.MEDIUM, List.of(AgentWorkflowType.PRODUCT_QA_WORKFLOW))));
        AgentToolRegistry registry = new AgentToolRegistry(properties, List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "query",
                AgentWorkflowType.PRODUCT_QA_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of("query", "耳机")), context, 0);

        assertTrue(execution.result().success());
        assertEquals(AgentRiskLevel.MEDIUM, execution.riskLevel());
    }

    @Test
    void executeShouldBlockWhenToolLimitExceeded() {
        AgentProperties properties = new AgentProperties();
        properties.setMaxToolCallsPerTurn(1);
        AgentToolRegistry registry = new AgentToolRegistry(properties, List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "query",
                AgentWorkflowType.PRODUCT_QA_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of("query", "耳机")), context, 1);

        assertFalse(execution.result().success());
        assertTrue(execution.result().summary().contains("上限"));
    }

    @Test
    void executeShouldBlockUnknownToolArgument() {
        AgentToolRegistry registry = new AgentToolRegistry(new AgentProperties(), List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "query",
                AgentWorkflowType.PRODUCT_QA_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of(
                "query", "耳机",
                "dropTable", true)), context, 0);

        assertFalse(execution.result().success());
        assertTrue(execution.result().summary().contains("允许列表"));
    }

    @Test
    void executeShouldBlockMissingRequiredToolArgument() {
        AgentToolRegistry registry = new AgentToolRegistry(new AgentProperties(), List.of(new ProductStubTool()));
        AgentToolExecutionContext context = new AgentToolExecutionContext(
                "u1",
                "s1",
                "query",
                AgentWorkflowType.PRODUCT_QA_WORKFLOW);

        AgentToolExecution execution = registry.execute("product_stub_tool", new AgentToolRequest(Map.of()), context, 0);

        assertFalse(execution.result().success());
        assertTrue(execution.result().summary().contains("必需"));
    }

    private static class ProductStubTool implements AgentTool {

        @Override
        public String name() {
            return "product_stub_tool";
        }

        @Override
        public AgentRiskLevel riskLevel() {
            return AgentRiskLevel.LOW;
        }

        @Override
        public Set<AgentWorkflowType> allowedWorkflows() {
            return Set.of(AgentWorkflowType.PRODUCT_QA_WORKFLOW);
        }

        @Override
        public Set<String> requiredArguments() {
            return Set.of("query");
        }

        @Override
        public AgentToolResult execute(AgentToolRequest request, AgentToolExecutionContext context) {
            return AgentToolResult.success("ok", null);
        }
    }
}
