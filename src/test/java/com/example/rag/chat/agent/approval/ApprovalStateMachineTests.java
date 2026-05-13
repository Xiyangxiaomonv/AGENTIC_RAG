package com.example.rag.chat.agent.approval;

import com.example.rag.chat.config.AgentProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApprovalStateMachineTests {

    private final ApprovalStateMachine stateMachine = new ApprovalStateMachine(new AgentProperties());

    @Test
    void canTransitionShouldAllowConfiguredPath() {
        assertTrue(stateMachine.canTransition("CREATED", "PENDING_REVIEW"));
        assertTrue(stateMachine.canTransition("PENDING_REVIEW", "APPROVED"));
        assertTrue(stateMachine.canTransition("APPROVED", "CLOSED"));
    }

    @Test
    void canTransitionShouldBlockInvalidJump() {
        assertFalse(stateMachine.canTransition("CREATED", "APPROVED"));
        assertFalse(stateMachine.canTransition("CLOSED", "PENDING_REVIEW"));
    }

    @Test
    void isTerminalShouldFollowConfig() {
        assertTrue(stateMachine.isTerminal("APPROVED"));
        assertTrue(stateMachine.isTerminal("CLOSED"));
        assertFalse(stateMachine.isTerminal("PENDING_REVIEW"));
    }
}
