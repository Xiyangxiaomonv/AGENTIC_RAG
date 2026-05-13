package com.example.rag.chat.agent;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AgentChatService agentChatService;
    private final AgentChatStreamService agentChatStreamService;

    public AgentController(AgentChatService agentChatService,
                           AgentChatStreamService agentChatStreamService) {
        this.agentChatService = agentChatService;
        this.agentChatStreamService = agentChatStreamService;
    }

    @PostMapping("/chat")
    @ResponseStatus(HttpStatus.OK)
    public AgentChatResponse chat(@RequestBody AgentChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message must not be blank");
        }
        return agentChatService.chat(request.userId(), request.sessionId(), request.message());
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody AgentChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message must not be blank");
        }
        return agentChatStreamService.stream(request.userId(), request.sessionId(), request.message());
    }
}
