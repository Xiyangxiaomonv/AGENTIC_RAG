package com.example.rag.chat.agent;

import java.util.ArrayList;
import java.util.List;

class AgentStreamSafetyBuffer {

    private static final int MAX_BUFFER_LENGTH = 180;

    private final AgentChatService agentChatService;
    private final AgentWorkflowRun run;
    private final StringBuilder pending = new StringBuilder();
    private final StringBuilder emitted = new StringBuilder();
    private boolean fallbackEmitted;

    AgentStreamSafetyBuffer(AgentChatService agentChatService, AgentWorkflowRun run) {
        this.agentChatService = agentChatService;
        this.run = run;
    }

    List<String> append(String token) {
        if (token == null || token.isEmpty() || fallbackEmitted) {
            return List.of();
        }

        pending.append(token);
        List<String> safeSegments = new ArrayList<>();
        while (true) {
            int boundary = findFlushBoundary(pending);
            if (boundary < 0 && pending.length() < MAX_BUFFER_LENGTH) {
                break;
            }

            int end = boundary >= 0 ? boundary + 1 : pending.length();
            String segment = pending.substring(0, end);
            pending.delete(0, end);

            if (!appendIfSafe(segment, safeSegments)) {
                pending.setLength(0);
                break;
            }
        }
        return safeSegments;
    }

    List<String> finish() {
        List<String> safeSegments = new ArrayList<>();
        if (!fallbackEmitted && pending.length() > 0) {
            String segment = pending.toString();
            pending.setLength(0);
            appendIfSafe(segment, safeSegments);
        }
        return safeSegments;
    }

    String emittedAnswer() {
        return emitted.toString();
    }

    boolean hasEmittedAnswer() {
        return !emitted.isEmpty();
    }

    private boolean appendIfSafe(String segment, List<String> safeSegments) {
        String candidate = emitted + segment;
        String verified = agentChatService.verifyAnswer(candidate, run);
        if (!candidate.equals(verified)) {
            emitted.setLength(0);
            emitted.append(verified);
            safeSegments.clear();
            safeSegments.add(verified);
            fallbackEmitted = true;
            return false;
        }
        emitted.append(segment);
        safeSegments.add(segment);
        return true;
    }

    private static int findFlushBoundary(StringBuilder text) {
        for (int index = 0; index < text.length(); index++) {
            char ch = text.charAt(index);
            if (ch == '\n' || ch == '。' || ch == '！' || ch == '？' || ch == ';' || ch == '；') {
                return index;
            }
        }
        return -1;
    }
}
