package com.example.rag.chat.api;

import com.example.rag.chat.service.ChatService;
import com.example.rag.chat.service.ChatResult;
import com.example.rag.chat.service.ChatStreamService;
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
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatStreamService chatStreamService;

    public ChatController(ChatService chatService, ChatStreamService chatStreamService) {
        this.chatService = chatService;
        this.chatStreamService = chatStreamService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.OK)
    public ChatResponse chat(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message must not be blank");
        }

        ChatResult result = chatService.chat(request.userId(), request.sessionId(), request.message());
        return new ChatResponse(request.userId(), request.sessionId(), result.answer(), result.citations());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message must not be blank");
        }

        return chatStreamService.stream(request.userId(), request.sessionId(), request.message());
    }
}
