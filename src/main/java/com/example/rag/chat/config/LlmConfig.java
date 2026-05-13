package com.example.rag.chat.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.StreamingChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({LlmProperties.class, RagProperties.class, PromptProperties.class, MemoryProperties.class, EmbeddingProperties.class, MultimodalProperties.class, AgentProperties.class, KnowledgeSeedProperties.class})
public class LlmConfig {

    @Bean
    public ChatLanguageModel chatLanguageModel(LlmProperties llmProperties) {
        if (!"openai".equalsIgnoreCase(llmProperties.getProvider())) {
            throw new IllegalArgumentException("Only llm.provider=openai is supported in step 2.");
        }

        if (llmProperties.getApiKey() == null
                || llmProperties.getApiKey().isBlank()
                || "replace-me".equals(llmProperties.getApiKey())) {
            throw new IllegalArgumentException("Please set llm.api-key via LLM_API_KEY.");
        }

        return OpenAiChatModel.builder()
                .apiKey(llmProperties.getApiKey())
                .baseUrl(llmProperties.getBaseUrl())
                .modelName(llmProperties.getChatModel())
                .temperature(llmProperties.getTemperature())
                .maxTokens(llmProperties.getMaxOutputTokens())
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .build();
    }

    @Bean
    public StreamingChatLanguageModel streamingChatLanguageModel(LlmProperties llmProperties) {
        if (!"openai".equalsIgnoreCase(llmProperties.getProvider())) {
            throw new IllegalArgumentException("Only llm.provider=openai is supported in step 2.");
        }

        if (llmProperties.getApiKey() == null
                || llmProperties.getApiKey().isBlank()
                || "replace-me".equals(llmProperties.getApiKey())) {
            throw new IllegalArgumentException("Please set llm.api-key via LLM_API_KEY.");
        }

        return OpenAiStreamingChatModel.builder()
                .apiKey(llmProperties.getApiKey())
                .baseUrl(llmProperties.getBaseUrl())
                .modelName(llmProperties.getChatModel())
                .temperature(llmProperties.getTemperature())
                .maxTokens(llmProperties.getMaxOutputTokens())
                .timeout(Duration.ofSeconds(llmProperties.getTimeoutSeconds()))
                .build();
    }
}
