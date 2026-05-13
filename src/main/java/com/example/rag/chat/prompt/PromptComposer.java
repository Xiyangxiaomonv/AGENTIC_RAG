package com.example.rag.chat.prompt;

import com.example.rag.chat.config.PromptProperties;
import com.example.rag.chat.rag.RetrievedSnippet;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class PromptComposer {

    private final PromptProperties promptProperties;

    public PromptComposer(PromptProperties promptProperties) {
        this.promptProperties = promptProperties;
    }

    public String buildPrompt(String conversation,
                              String userMessage,
                              List<RetrievedSnippet> snippets,
                              boolean includeSnippets) {
        String context = snippets.stream()
                .map(item -> "[source=" + item.source() + ",score=" + String.format("%.3f", item.score()) + "] " + item.content())
                .collect(Collectors.joining("\n"));

        StringBuilder builder = new StringBuilder();
        builder.append("你是一个支持多轮对话的知识库问答助手。\n");

        if (promptProperties.getVersion() != null && !promptProperties.getVersion().isBlank()) {
            builder.append("提示词版本: ").append(promptProperties.getVersion()).append("\n");
        }

        if (promptProperties.getSystemInstruction() != null && !promptProperties.getSystemInstruction().isBlank()) {
            builder.append(promptProperties.getSystemInstruction()).append("\n");
        }

        if (promptProperties.getAnswerStyle() != null && !promptProperties.getAnswerStyle().isBlank()) {
            builder.append("回答风格: ").append(promptProperties.getAnswerStyle()).append("\n");
        }

        if (promptProperties.isGuardrailEnabled()) {
            builder.append("约束: 仅基于历史对话和知识片段回答，不要编造；若证据不足，请明确说明。\n");
        }

        if (conversation != null && !conversation.isBlank()) {
            builder.append("\n历史对话:\n").append(conversation).append("\n");
        }

        builder.append("\n用户问题:\n").append(userMessage).append("\n");

        if (includeSnippets) {
            builder.append("\n知识片段:\n").append(context).append("\n");
        }

        builder.append("\n请输出简明、准确的答案。");
        return builder.toString();
    }
}
