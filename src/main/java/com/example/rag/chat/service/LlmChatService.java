package com.example.rag.chat.service;

import com.example.rag.chat.api.ChatCitation;
import com.example.rag.chat.config.MemoryProperties;
import com.example.rag.chat.config.PromptProperties;
import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.memory.ChatMemoryMessage;
import com.example.rag.chat.memory.ChatMemoryService;
import com.example.rag.chat.rag.RagRetriever;
import com.example.rag.chat.rag.RetrievedSnippet;
import dev.langchain4j.model.chat.ChatLanguageModel;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import com.example.rag.chat.prompt.PromptComposer;

@Service
public class LlmChatService implements ChatService {

    private final ChatLanguageModel chatLanguageModel;
    private final RagRetriever ragRetriever;
    private final RagProperties ragProperties;
    private final PromptProperties promptProperties;
    private final MemoryProperties memoryProperties;
    private final ChatMemoryService chatMemoryService;
    private final PromptComposer promptComposer;

    public LlmChatService(ChatLanguageModel chatLanguageModel,
                          RagRetriever ragRetriever,
                          RagProperties ragProperties,
                          PromptProperties promptProperties,
                          MemoryProperties memoryProperties,
                          ChatMemoryService chatMemoryService,
                          PromptComposer promptComposer) {
        this.chatLanguageModel = chatLanguageModel;
        this.ragRetriever = ragRetriever;
        this.ragProperties = ragProperties;
        this.promptProperties = promptProperties;
        this.memoryProperties = memoryProperties;
        this.chatMemoryService = chatMemoryService;
        this.promptComposer = promptComposer;
    }

    @Override
    public ChatResult chat(String userId, String sessionId, String userMessage) {
        String conversation = buildConversationHistory(userId, sessionId);
        if (!ragProperties.isEnabled()) {
            String answer = chatLanguageModel.generate(promptComposer.buildPrompt(conversation, userMessage, List.of(), false));
            if (memoryProperties.isEnabled()) {
                chatMemoryService.appendUserMessage(userId, sessionId, userMessage);
                chatMemoryService.appendAssistantMessage(userId, sessionId, answer);
            }
            return new ChatResult(answer, List.of());
        }

        List<RetrievedSnippet> snippets = ragRetriever.retrieve(
                userMessage,
                ragProperties.getTopK(),
                ragProperties.getMinScore());

        if (snippets.isEmpty()) {
            String noEvidenceReply = promptProperties.getNoEvidenceReply();
            if (memoryProperties.isEnabled()) {
                chatMemoryService.appendUserMessage(userId, sessionId, userMessage);
                chatMemoryService.appendAssistantMessage(userId, sessionId, noEvidenceReply);
            }
            return new ChatResult(noEvidenceReply, List.of());
        }

        String prompt = promptComposer.buildPrompt(conversation, userMessage, snippets, true);
        String answer = chatLanguageModel.generate(prompt);

        if (memoryProperties.isEnabled()) {
            chatMemoryService.appendUserMessage(userId, sessionId, userMessage);
            chatMemoryService.appendAssistantMessage(userId, sessionId, answer);
        }

        List<ChatCitation> citations = ragProperties.isCitationEnabled()
                ? snippets.stream()
            .map(item -> new ChatCitation(
                item.source(),
                shorten(item.content(), 120),
                item.score(),
                CitationSourceTypeResolver.resolve(item.source(), item.content())))
                .collect(Collectors.toList())
                : List.of();

        return new ChatResult(answer, citations);
    }

    private String buildConversationHistory(String userId, String sessionId) {
        if (!memoryProperties.isEnabled()) {
            return "";
        }

        int maxMessages = Math.max(memoryProperties.getShortTermWindow(), 1) * 2;
        List<ChatMemoryMessage> messages = chatMemoryService.loadRecentMessages(userId, sessionId, maxMessages);
        if (messages.isEmpty()) {
            return "";
        }

        List<String> lines = new ArrayList<>();
        for (ChatMemoryMessage message : messages) {
            String role = "USER".equalsIgnoreCase(message.role()) ? "用户" : "助手";
            lines.add(role + ": " + message.content());
        }
        return String.join("\n", lines);
    }

    private static String shorten(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen) + "...";
    }
}
