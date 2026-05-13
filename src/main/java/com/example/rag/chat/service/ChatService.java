package com.example.rag.chat.service;

public interface ChatService {

    ChatResult chat(String userId, String sessionId, String userMessage);
}
