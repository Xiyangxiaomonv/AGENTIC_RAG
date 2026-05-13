package com.example.rag.chat.agent.tool;

import com.example.rag.chat.agent.AgentRiskLevel;
import com.example.rag.chat.agent.AgentTool;
import com.example.rag.chat.agent.AgentToolExecutionContext;
import com.example.rag.chat.agent.AgentToolRequest;
import com.example.rag.chat.agent.AgentToolResult;
import com.example.rag.chat.agent.AgentWorkflowType;
import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.rag.RagRetriever;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AgentRagSearchTool implements AgentTool {

    public static final String NAME = "rag_search";

    private final RagRetriever ragRetriever;
    private final RagProperties ragProperties;

    public AgentRagSearchTool(RagRetriever ragRetriever, RagProperties ragProperties) {
        this.ragRetriever = ragRetriever;
        this.ragProperties = ragProperties;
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
        return Set.of(
                AgentWorkflowType.ORDER_QUERY_WORKFLOW,
                AgentWorkflowType.PRODUCT_QA_WORKFLOW,
                AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW,
                AgentWorkflowType.USER_DATA_WORKFLOW,
                AgentWorkflowType.GENERAL_SUPPORT_WORKFLOW);
    }

    @Override
    public Set<String> requiredArguments() {
        return Set.of("query");
    }

    @Override
    public AgentToolResult execute(AgentToolRequest request, AgentToolExecutionContext context) {
        String query = request.getString("query");
        if (query == null || query.isBlank()) {
            query = context.message();
        }
        var snippets = ragRetriever.retrieve(query, Math.max(ragProperties.getTopK(), 3), ragProperties.getMinScore());
        return AgentToolResult.success("召回知识片段 " + snippets.size() + " 条", snippets);
    }
}
