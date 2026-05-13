package com.example.rag.chat.service;

import com.example.rag.chat.api.ChatCitation;
import com.example.rag.chat.config.MemoryProperties;
import com.example.rag.chat.config.PromptProperties;
import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.memory.ChatMemoryMessage;
import com.example.rag.chat.memory.ChatMemoryService;
import com.example.rag.chat.prompt.PromptComposer;
import com.example.rag.chat.rag.RagRetriever;
import com.example.rag.chat.rag.RetrievedSnippet;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.StreamingResponseHandler;
import dev.langchain4j.model.output.Response;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class LlmChatStreamService implements ChatStreamService {

    private final StreamingChatLanguageModel streamingChatLanguageModel;
    private final RagRetriever ragRetriever;
    private final RagProperties ragProperties;
    private final PromptProperties promptProperties;
    private final MemoryProperties memoryProperties;
    private final ChatMemoryService chatMemoryService;
    private final PromptComposer promptComposer;
    
    // Thread pool for streaming tasks (configurable core threads)
    private final ExecutorService streamingExecutor = Executors.newFixedThreadPool(10);
    // Thread pool for heartbeat tasks
    private final ScheduledExecutorService heartbeatExecutor = Executors.newScheduledThreadPool(5);

    public LlmChatStreamService(StreamingChatLanguageModel streamingChatLanguageModel,
                                RagRetriever ragRetriever,
                                RagProperties ragProperties,
                                PromptProperties promptProperties,
                                MemoryProperties memoryProperties,
                                ChatMemoryService chatMemoryService,
                                PromptComposer promptComposer) {
        this.streamingChatLanguageModel = streamingChatLanguageModel;
        this.ragRetriever = ragRetriever;
        this.ragProperties = ragProperties;
        this.promptProperties = promptProperties;
        this.memoryProperties = memoryProperties;
        this.chatMemoryService = chatMemoryService;
        this.promptComposer = promptComposer;
    }

    @Override
    public SseEmitter stream(String userId, String sessionId, String userMessage) {
        // Set timeout: -1 means no timeout, or set to 5 minutes = 300000ms
        SseEmitter emitter = new SseEmitter(300000L);
        
        // Submit to thread pool with heartbeat monitoring
        streamingExecutor.submit(() -> {
            ScheduledFuture<?> heartbeat = heartbeatExecutor.scheduleAtFixedRate(
                    () -> sendHeartbeat(emitter),
                    30,
                    30,
                    TimeUnit.SECONDS);
            try {
                doStream(emitter, userId, sessionId, userMessage);
            } finally {
                heartbeat.cancel(true);
            }
        });
        
        return emitter;
    }

    private void doStream(SseEmitter emitter, String userId, String sessionId, String userMessage) {
        try {
            String conversation = buildConversationHistory(userId, sessionId);
            List<RetrievedSnippet> snippets = ragProperties.isEnabled()
                    ? ragRetriever.retrieve(userMessage, ragProperties.getTopK(), ragProperties.getMinScore())
                    : List.of();

            if (ragProperties.isEnabled() && snippets.isEmpty()) {
                String reply = promptProperties.getNoEvidenceReply();
                sendDelta(emitter, reply);
                persistMemory(userId, sessionId, userMessage, reply);
                sendCompletion(emitter, List.of());
                emitter.complete();
                return;
            }

            String prompt = promptComposer.buildPrompt(conversation, userMessage, snippets, ragProperties.isEnabled());
            StringBuilder answerBuffer = new StringBuilder();

            StreamingResponseHandler<AiMessage> handler = new StreamingResponseHandler<>() {
                @Override
                public void onNext(String token) {
                    if (token == null || token.isEmpty()) {
                        return;
                    }
                    answerBuffer.append(token);
                    sendDelta(emitter, token);
                }

                @Override
                public void onComplete(Response<AiMessage> response) {
                    String answer = answerBuffer.toString();
                    persistMemory(userId, sessionId, userMessage, answer);
                    sendCompletion(emitter, buildCitations(snippets));
                    emitter.complete();
                }

                @Override
                public void onError(Throwable error) {
                    sendError(emitter, error);
                    try {
                        emitter.completeWithError(error);
                    } catch (Exception e) {
                        System.err.println("Failed to complete emitter with error: " + e.getMessage());
                    }
                }
            };

            streamingChatLanguageModel.generate(prompt, handler);
        } catch (Throwable error) {
            sendError(emitter, error);
            try {
                emitter.completeWithError(error);
            } catch (Exception e) {
                System.err.println("Failed to complete emitter: " + e.getMessage());
            }
        }
    }

    private void sendDelta(SseEmitter emitter, String token) {
        try {
            emitter.send(SseEmitter.event().name("delta").data(token));
        } catch (Exception error) {
            throw new RuntimeException(error);
        }
    }

    private void sendCompletion(SseEmitter emitter, List<ChatCitation> citations) {
        try {
            emitter.send(SseEmitter.event().name("complete").data(citations));
        } catch (Exception error) {
            throw new RuntimeException(error);
        }
    }

    /**
     * Send periodic heartbeat events to keep connection alive
     * Client can use this to detect server availability
     */
    private void sendHeartbeat(SseEmitter emitter) {
        try {
            emitter.send(SseEmitter.event().name("heartbeat").data(System.currentTimeMillis()));
        } catch (IOException e) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Send structured error event to client
     */
    private void sendError(SseEmitter emitter, Throwable error) {
        try {
            Map<String, Object> errorEvent = Map.of(
                "code", "STREAMING_ERROR",
                "message", error.getMessage() != null ? error.getMessage() : "Unknown error occurred",
                "timestamp", System.currentTimeMillis()
            );
            emitter.send(SseEmitter.event().name("error").data(errorEvent));
        } catch (Exception e) {
            // If we can't send error event, log it
            System.err.println("Failed to send error event: " + e.getMessage());
        }
    }

    private void persistMemory(String userId, String sessionId, String userMessage, String answer) {
        if (!memoryProperties.isEnabled()) {
            return;
        }
        chatMemoryService.appendUserMessage(userId, sessionId, userMessage);
        chatMemoryService.appendAssistantMessage(userId, sessionId, answer);
    }

    private List<ChatCitation> buildCitations(List<RetrievedSnippet> snippets) {
        if (!ragProperties.isCitationEnabled()) {
            return List.of();
        }
        return snippets.stream()
            .map(item -> new ChatCitation(
                item.source(),
                shorten(item.content(), 120),
                item.score(),
                CitationSourceTypeResolver.resolve(item.source(), item.content())))
                .collect(Collectors.toList());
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

    @PreDestroy
    public void shutdownExecutors() {
        streamingExecutor.shutdownNow();
        heartbeatExecutor.shutdownNow();
    }
}
