package com.example.rag.chat.agent.approval;

import com.example.rag.chat.config.AgentProperties;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ApprovalStateMachine {

    private final AgentProperties agentProperties;

    public ApprovalStateMachine(AgentProperties agentProperties) {
        this.agentProperties = agentProperties;
    }

    public String initialState() {
        String configured = agentProperties.getApproval().getInitialState();
        return configured == null || configured.isBlank() ? "CREATED" : configured;
    }

    public List<String> allowedNextStates(String currentState) {
        if (currentState == null || currentState.isBlank()) {
            return List.of();
        }
        return agentProperties.getApproval().getTransitions()
                .getOrDefault(currentState, List.of());
    }

    public boolean canTransition(String fromState, String toState) {
        return allowedNextStates(fromState).contains(toState);
    }

    public boolean isTerminal(String state) {
        return agentProperties.getApproval().getTerminalStates().contains(state);
    }
}
