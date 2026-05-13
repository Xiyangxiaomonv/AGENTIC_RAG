package com.example.rag.chat.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface ChatStreamService {

    SseEmitter stream(String userId, String sessionId, String userMessage);
}
