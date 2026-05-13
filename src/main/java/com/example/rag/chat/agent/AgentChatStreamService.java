package com.example.rag.chat.agent;

import jakarta.annotation.PreDestroy;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.StreamingResponseHandler;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.output.Response;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class AgentChatStreamService {

    private final AgentChatService agentChatService;
    private final StreamingChatLanguageModel streamingChatLanguageModel;
    private final ExecutorService streamingExecutor = Executors.newFixedThreadPool(10);
    private final ScheduledExecutorService heartbeatExecutor = Executors.newScheduledThreadPool(5);

    public AgentChatStreamService(AgentChatService agentChatService,
                                  StreamingChatLanguageModel streamingChatLanguageModel) {
        this.agentChatService = agentChatService;
        this.streamingChatLanguageModel = streamingChatLanguageModel;
    }

    public SseEmitter stream(String userId, String sessionId, String message) {
        SseEmitter emitter = new SseEmitter(300000L);
        streamingExecutor.submit(() -> {
            ScheduledFuture<?> heartbeat = heartbeatExecutor.scheduleAtFixedRate(
                    () -> sendEvent(emitter, "heartbeat", System.currentTimeMillis()),
                    30,
                    30,
                    TimeUnit.SECONDS);
            try {
                doStream(emitter, userId, sessionId, message);
            } finally {
                heartbeat.cancel(true);
            }
        });
        return emitter;
    }

    private void doStream(SseEmitter emitter, String userId, String sessionId, String message) {
        try {
            AgentWorkflowRun run = agentChatService.runWorkflow(userId, sessionId, message);
            sendEvent(emitter, "workflow", new AgentWorkflowView(
                    run.userId(),
                    run.sessionId(),
                    run.decision().intent(),
                    run.decision().riskLevel(),
                    run.decision().workflowType(),
                    run.decision().humanHandoff()));
            for (AgentToolExecution execution : run.executions()) {
                sendEvent(emitter, "tool", execution.toView());
            }

            String answer;
            if (agentChatService.requiresOrderNo(run)) {
                agentChatService.waitForOrderNo(run);
                answer = agentChatService.orderNoRequiredAnswer();
                sendEvent(emitter, "delta", answer);
                sendEvent(emitter, "complete", agentChatService.buildResponse(run, answer));
                emitter.complete();
            } else {
                streamVerifiedAnswer(emitter, run);
            }
        } catch (Throwable error) {
            sendEvent(emitter, "error", Map.of(
                    "code", "AGENT_STREAMING_ERROR",
                    "message", error.getMessage() == null || error.getMessage().isBlank() ? "Unknown error" : error.getMessage(),
                    "timestamp", System.currentTimeMillis()));
            try {
                emitter.completeWithError(error);
            } catch (Exception ignored) {
                // Client may already have disconnected.
            }
        }
    }

    private void streamVerifiedAnswer(SseEmitter emitter, AgentWorkflowRun run) {
        AgentStreamSafetyBuffer safetyBuffer = new AgentStreamSafetyBuffer(agentChatService, run);
        StreamingResponseHandler<AiMessage> handler = new StreamingResponseHandler<>() {
            @Override
            public void onNext(String token) {
                if (token == null || token.isEmpty()) {
                    return;
                }
                for (String safeSegment : safetyBuffer.append(token)) {
                    sendEvent(emitter, "delta", safeSegment);
                }
            }

            @Override
            public void onComplete(Response<AiMessage> response) {
                for (String safeSegment : safetyBuffer.finish()) {
                    sendEvent(emitter, "delta", safeSegment);
                }
                String answer = safetyBuffer.hasEmittedAnswer()
                        ? safetyBuffer.emittedAnswer()
                        : agentChatService.verifyAnswer("", run);
                sendEvent(emitter, "complete", agentChatService.buildResponse(run, answer));
                emitter.complete();
            }

            @Override
            public void onError(Throwable error) {
                sendEvent(emitter, "error", Map.of(
                        "code", "AGENT_STREAMING_ERROR",
                        "message", error.getMessage() == null || error.getMessage().isBlank() ? "Unknown error" : error.getMessage(),
                        "timestamp", System.currentTimeMillis()));
                emitter.completeWithError(error);
            }
        };

        streamingChatLanguageModel.generate(agentChatService.buildPrompt(run), handler);
    }

    private void sendEvent(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (IOException exception) {
            throw new RuntimeException(exception);
        }
    }

    @PreDestroy
    public void shutdown() {
        streamingExecutor.shutdownNow();
        heartbeatExecutor.shutdownNow();
    }

    public record AgentWorkflowView(
            String userId,
            String sessionId,
            AgentIntent intent,
            AgentRiskLevel riskLevel,
            AgentWorkflowType workflowType,
            boolean humanHandoff) {
    }
}
