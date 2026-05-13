package com.example.rag.chat.agent.tool;

import com.example.rag.chat.agent.AgentRiskLevel;
import com.example.rag.chat.agent.AgentTool;
import com.example.rag.chat.agent.AgentToolExecutionContext;
import com.example.rag.chat.agent.AgentToolRequest;
import com.example.rag.chat.agent.AgentToolResult;
import com.example.rag.chat.agent.AgentWorkflowType;
import com.example.rag.chat.commerce.CommerceProductRepository;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AgentProductSearchTool implements AgentTool {

    public static final String NAME = "product_search";

    private final CommerceProductRepository productRepository;

    public AgentProductSearchTool(CommerceProductRepository productRepository) {
        this.productRepository = productRepository;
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
                AgentWorkflowType.PRODUCT_QA_WORKFLOW,
                AgentWorkflowType.SHOPPING_GUIDE_WORKFLOW);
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
        var products = productRepository.searchCandidates(query, 5);
        return AgentToolResult.success("查询候选商品 " + products.size() + " 条", products);
    }
}
