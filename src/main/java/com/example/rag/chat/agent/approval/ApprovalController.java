package com.example.rag.chat.agent.approval;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent/approvals")
public class ApprovalController {

    private final ApprovalWorkflowService approvalWorkflowService;

    public ApprovalController(ApprovalWorkflowService approvalWorkflowService) {
        this.approvalWorkflowService = approvalWorkflowService;
    }

    @GetMapping("/{ticketId}")
    public ApprovalTicketView getTicket(@PathVariable Long ticketId) {
        return approvalWorkflowService.getTicket(ticketId);
    }

    @GetMapping("/{ticketId}/transitions")
    public List<ApprovalTransitionView> listTransitions(@PathVariable Long ticketId) {
        return approvalWorkflowService.listTransitions(ticketId);
    }

    @PostMapping("/{ticketId}/transition")
    @ResponseStatus(HttpStatus.OK)
    public ApprovalTicketView transition(@PathVariable Long ticketId,
                                         @RequestBody ApprovalTransitionRequest request) {
        return approvalWorkflowService.transition(
                ticketId,
                request == null ? null : request.targetState(),
                request == null ? null : request.operator(),
                request == null ? null : request.comment());
    }
}
