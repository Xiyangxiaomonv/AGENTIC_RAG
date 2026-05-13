package com.example.rag.chat.api;

import com.example.rag.chat.service.ChatService;
import com.example.rag.chat.service.ChatStreamService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatControllerStreamTests {

    @Test
    void streamShouldReturnEmitter() {
        ChatService chatService = (userId, sessionId, userMessage) -> null;
        ChatStreamService chatStreamService = (userId, sessionId, userMessage) -> new SseEmitter();
        ChatController controller = new ChatController(chatService, chatStreamService);

        SseEmitter emitter = controller.stream(new ChatRequest("u1", "s1", "你好"));

        assertNotNull(emitter);
    }

    @Test
    void streamShouldRejectBlankMessage() {
        ChatService chatService = (userId, sessionId, userMessage) -> null;
        ChatStreamService chatStreamService = (userId, sessionId, userMessage) -> new SseEmitter();
        ChatController controller = new ChatController(chatService, chatStreamService);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.stream(new ChatRequest("u1", "s1", "")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
