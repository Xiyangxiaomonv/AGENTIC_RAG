package com.example.rag.chat.agent;

import com.example.rag.chat.agent.risk.RiskClassification;
import com.example.rag.chat.agent.risk.RiskClassifierService;
import com.example.rag.chat.config.AgentProperties;
import com.example.rag.chat.config.AgentProperties.WorkflowProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class AgentWorkflowPlanner {

    private final AgentProperties agentProperties;
    private final RiskClassifierService riskClassifierService;

    public AgentWorkflowPlanner(AgentProperties agentProperties) {
        this(agentProperties, new RiskClassifierService(agentProperties));
    }

    @Autowired
    public AgentWorkflowPlanner(AgentProperties agentProperties, RiskClassifierService riskClassifierService) {
        this.agentProperties = agentProperties;
        this.riskClassifierService = riskClassifierService;
    }

    public AgentWorkflowDecision decide(String message) {
        String text = message == null ? "" : message.toLowerCase();
        WorkflowProperties highRiskWorkflow = highRiskWorkflow();
        if (highRiskWorkflow != null && containsAny(text, highRiskWorkflow)) {
            return toDecision(highRiskWorkflow);
        }

        RiskClassification riskClassification = riskClassifierService.classify(message);
        if (riskClassification.shouldHandoff() && highRiskWorkflow != null) {
            return toDecision(highRiskWorkflow);
        }

        WorkflowProperties matched = agentProperties.enabledWorkflowsByPriority().stream()
                .filter(workflow -> workflow.getWorkflowType() != AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW)
                .filter(workflow -> !workflow.getMatchAny().isEmpty())
                .filter(workflow -> containsAny(text, workflow))
                .findFirst()
                .orElseGet(agentProperties::defaultWorkflowDefinition);

        return toDecision(matched);
    }

    private WorkflowProperties highRiskWorkflow() {
        String configuredKey = agentProperties.getRiskClassifier().getHighRiskWorkflow();
        WorkflowProperties byKey = agentProperties.getWorkflows().get(configuredKey);
        if (byKey != null && byKey.isEnabled()) {
            return byKey;
        }
        return agentProperties.workflowFor(AgentWorkflowType.HIGH_RISK_HUMAN_HANDOFF_WORKFLOW)
                .orElse(null);
    }

    private AgentWorkflowDecision toDecision(WorkflowProperties workflow) {
        return new AgentWorkflowDecision(
                workflow.getIntent(),
                workflow.getRiskLevel(),
                workflow.getWorkflowType(),
                workflow.isHumanHandoff() && agentProperties.isHighRiskHumanHandoff());
    }

    private static boolean containsAny(String text, WorkflowProperties workflow) {
        for (String term : workflow.getMatchAny()) {
            if (term != null && !term.isBlank() && text.contains(term.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}
