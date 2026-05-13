package com.example.rag.chat.service;

import com.example.rag.chat.api.ChatCitation;
import java.util.List;

public record ChatResult(String answer, List<ChatCitation> citations) {
}
