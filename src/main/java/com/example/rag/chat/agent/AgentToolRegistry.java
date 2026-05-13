package com.example.rag.chat.agent;

import com.example.rag.chat.config.AgentProperties;
import com.example.rag.chat.config.AgentProperties.ToolPolicyProperties;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class AgentToolRegistry {

    private final AgentProperties agentProperties;
    private final AgentToolAuditService auditService;
    private final Map<String, AgentTool> tools = new HashMap<>();

    public AgentToolRegistry(AgentProperties agentProperties, List<AgentTool> agentTools) {
        this(agentProperties, agentTools, null);
    }

    @Autowired
    public AgentToolRegistry(AgentProperties agentProperties,
                             List<AgentTool> agentTools,
                             AgentToolAuditService auditService) {
        this.agentProperties = agentProperties;
        this.auditService = auditService;
        for (AgentTool tool : agentTools) {
            tools.put(tool.name(), tool);
        }
    }

    public AgentToolExecution execute(String toolName,
                                      AgentToolRequest request,
                                      AgentToolExecutionContext context,
                                      int currentToolCallCount) {
        long startedAt = System.currentTimeMillis();
        AgentToolExecution execution;
        if (currentToolCallCount >= Math.max(agentProperties.getMaxToolCallsPerTurn(), 1)) {
            execution = blocked(toolName, "工具调用次数超过本轮上限");
            audit(execution, request, context, startedAt);
            return execution;
        }

        AgentTool tool = tools.get(toolName);
        if (tool == null) {
            execution = blocked(toolName, "工具不存在或未注册");
            audit(execution, request, context, startedAt);
            return execution;
        }
        ToolPolicyProperties policy = agentProperties.getTools().get(toolName);
        if (policy != null && !policy.isEnabled()) {
            execution = blocked(toolName, "工具已在配置中禁用");
            audit(execution, request, context, startedAt);
            return execution;
        }
        if (!allowedWorkflows(tool, policy).contains(context.workflowType())) {
            execution = blocked(toolName, "当前工作流不允许调用该工具");
            audit(execution, request, context, startedAt);
            return execution;
        }
        AgentRiskLevel riskLevel = configuredRiskLevel(tool, policy);
        if (riskLevel == AgentRiskLevel.HIGH) {
            execution = blocked(toolName, "高危工具不允许自动执行，已转人工处理");
            audit(execution, request, context, startedAt);
            return execution;
        }
        String schemaError = validateRequest(tool, request);
        if (schemaError != null) {
            execution = blocked(toolName, schemaError);
            audit(execution, request, context, startedAt);
            return execution;
        }

        try {
            execution = new AgentToolExecution(tool.name(), riskLevel, tool.execute(request, context));
        } catch (RuntimeException exception) {
            execution = new AgentToolExecution(tool.name(), riskLevel, AgentToolResult.failure("工具执行失败: " + exception.getMessage()));
        }
        audit(execution, request, context, startedAt);
        return execution;
    }

    private void audit(AgentToolExecution execution,
                       AgentToolRequest request,
                       AgentToolExecutionContext context,
                       long startedAt) {
        if (auditService == null || context == null) {
            return;
        }
        auditService.record(execution, request, context, System.currentTimeMillis() - startedAt);
    }

    private static Set<AgentWorkflowType> allowedWorkflows(AgentTool tool, ToolPolicyProperties policy) {
        if (policy != null && policy.getAllowedWorkflows() != null && !policy.getAllowedWorkflows().isEmpty()) {
            return Set.copyOf(policy.getAllowedWorkflows());
        }
        return tool.allowedWorkflows();
    }

    private static AgentRiskLevel configuredRiskLevel(AgentTool tool, ToolPolicyProperties policy) {
        if (policy != null && policy.getRiskLevel() != null) {
            return policy.getRiskLevel();
        }
        return tool.riskLevel();
    }

    private static String validateRequest(AgentTool tool, AgentToolRequest request) {
        Set<String> allowed = new HashSet<>();
        allowed.addAll(tool.requiredArguments());
        allowed.addAll(tool.optionalArguments());
        Set<String> provided = request == null ? Set.of() : request.argumentNames();
        if (!allowed.isEmpty()) {
            for (String name : provided) {
                if (!allowed.contains(name)) {
                    return "工具参数不在允许列表: " + name;
                }
            }
        } else if (!provided.isEmpty()) {
            return "该工具不接受外部参数";
        }
        for (String required : tool.requiredArguments()) {
            Object value = request == null ? null : request.get(required);
            if (value == null || String.valueOf(value).isBlank()) {
                return "缺少必需工具参数: " + required;
            }
        }
        return null;
    }

    private static AgentToolExecution blocked(String toolName, String reason) {
        return new AgentToolExecution(toolName, AgentRiskLevel.HIGH, AgentToolResult.failure(reason));
    }
}
