package com.example.rag.chat.agent;

import com.example.rag.chat.agent.tool.AgentOrderLookupTool;
import com.example.rag.chat.config.AgentProperties;
import com.example.rag.chat.config.AgentProperties.ToolStepProperties;
import com.example.rag.chat.config.AgentProperties.WorkflowProperties;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class AgentChatService {

    private final AgentProperties agentProperties;
    private final AgentWorkflowPlanner workflowPlanner;
    private final AgentToolRegistry toolRegistry;
    private final AgentPromptService promptService;
    private final AgentAnswerVerifier answerVerifier;
    private final AgentSlotMemoryService slotMemoryService;
    private final ChatLanguageModel chatLanguageModel;

    public AgentChatService(AgentProperties agentProperties,
                            AgentWorkflowPlanner workflowPlanner,
                            AgentToolRegistry toolRegistry,
                            AgentPromptService promptService,
                            AgentAnswerVerifier answerVerifier,
                            AgentSlotMemoryService slotMemoryService,
                            ChatLanguageModel chatLanguageModel) {
        this.agentProperties = agentProperties;
        this.workflowPlanner = workflowPlanner;
        this.toolRegistry = toolRegistry;
        this.promptService = promptService;
        this.answerVerifier = answerVerifier;
        this.slotMemoryService = slotMemoryService;
        this.chatLanguageModel = chatLanguageModel;
    }

    public AgentChatResponse chat(String userId, String sessionId, String message) {
        AgentWorkflowRun run = runWorkflow(userId, sessionId, message);
        if (requiresOrderNo(run)) {
            slotMemoryService.waitForOrderNo(run.userId(), run.sessionId(), message);
            return buildResponse(run, orderNoRequiredAnswer());
        }

        return buildResponse(run, generateVerifiedAnswer(run));
    }

    public String generateVerifiedAnswer(AgentWorkflowRun run) {
        String generated = generateRawAnswer(run);
        return verifyAnswer(generated, run);
    }

    public String generateRawAnswer(AgentWorkflowRun run) {
        String prompt = promptService.buildPrompt(run.message(), run.decision(), run.executions());
        return chatLanguageModel.generate(prompt);
    }

    public String buildPrompt(AgentWorkflowRun run) {
        return promptService.buildPrompt(run.message(), run.decision(), run.executions());
    }

    public String verifyAnswer(String answer, AgentWorkflowRun run) {
        return answerVerifier.verifyOrFallback(answer, run.decision(), run.executions());
    }

    public AgentChatResponse buildResponse(AgentWorkflowRun run, String answer) {
        return new AgentChatResponse(
                run.userId(),
                run.sessionId(),
                answer,
                run.decision().intent(),
                run.decision().riskLevel(),
                run.decision().workflowType(),
                run.decision().humanHandoff(),
                agentProperties.getPromptVersion(),
                run.executions().stream().map(AgentToolExecution::toView).toList());
    }

    public boolean requiresOrderNo(AgentWorkflowRun run) {
        return isOrderNoMissing(run);
    }

    public void waitForOrderNo(AgentWorkflowRun run) {
        slotMemoryService.waitForOrderNo(run.userId(), run.sessionId(), run.message());
    }

    public String orderNoRequiredAnswer() {
        return "需要先确认订单号，我才能查询物流或订单状态。请提供类似 OD202605130001 的订单号。";
    }

    public AgentWorkflowRun runWorkflow(String userId, String sessionId, String message) {
        String safeUserId = userId == null || userId.isBlank() ? "demo-user-1" : userId;
        String safeSessionId = sessionId == null || sessionId.isBlank() ? "agent-session" : sessionId;
        String normalizedMessage = slotMemoryService.normalizeMessage(safeUserId, safeSessionId, message);
        AgentWorkflowDecision decision = workflowPlanner.decide(normalizedMessage);
        AgentToolExecutionContext context = new AgentToolExecutionContext(safeUserId, safeSessionId, normalizedMessage, decision.workflowType());
        List<AgentToolExecution> executions = executeWorkflow(decision, context);
        return new AgentWorkflowRun(safeUserId, safeSessionId, normalizedMessage, decision, executions);
    }

    private List<AgentToolExecution> executeWorkflow(AgentWorkflowDecision decision,
                                                    AgentToolExecutionContext context) {
        List<AgentToolExecution> executions = new ArrayList<>();
        WorkflowProperties workflow = agentProperties.workflowFor(decision.workflowType())
                .orElseGet(agentProperties::defaultWorkflowDefinition);
        for (ToolStepProperties step : workflow.getSteps()) {
            if (step.getTool() == null || step.getTool().isBlank()) {
                continue;
            }
            execute(executions, step.getTool(), resolveArguments(step.getArguments(), context), context);
        }
        return executions;
    }

    private Map<String, Object> resolveArguments(Map<String, Object> arguments, AgentToolExecutionContext context) {
        Map<String, Object> resolved = new LinkedHashMap<>();
        if (arguments == null || arguments.isEmpty()) {
            return resolved;
        }
        for (Map.Entry<String, Object> entry : arguments.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String text) {
                resolved.put(entry.getKey(), text
                        .replace("{message}", context.message())
                        .replace("{userId}", context.userId())
                        .replace("{sessionId}", context.sessionId()));
            } else {
                resolved.put(entry.getKey(), value);
            }
        }
        return resolved;
    }

    private void execute(List<AgentToolExecution> executions,
                         String toolName,
                         Map<String, Object> arguments,
                         AgentToolExecutionContext context) {
        executions.add(toolRegistry.execute(toolName, new AgentToolRequest(arguments), context, executions.size()));
    }

    private static boolean isOrderNoMissing(AgentWorkflowRun run) {
        if (run.decision().workflowType() != AgentWorkflowType.ORDER_QUERY_WORKFLOW) {
            return false;
        }
        return run.executions().stream()
                .anyMatch(execution -> AgentOrderLookupTool.NAME.equals(execution.toolName())
                        && !execution.result().success()
                        && execution.result().summary() != null
                        && execution.result().summary().contains("缺少订单号"));
    }
}
