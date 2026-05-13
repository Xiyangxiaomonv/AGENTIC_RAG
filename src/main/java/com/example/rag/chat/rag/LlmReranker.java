package com.example.rag.chat.rag;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.input.PromptTemplate;
import java.util.List;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.Map;

/**
 * LLM-based reranker using cross-encoder style scoring
 * This uses the LLM to evaluate relevance of each snippet to the query
 * 
 * Note: This is more expensive (more LLM calls) than SimpleScoreReranker
 * Only enable if you need higher accuracy and can afford the cost
 */
@Component
@ConditionalOnProperty(name = "rag.rerank-provider", havingValue = "llm", matchIfMissing = false)
public class LlmReranker implements Reranker {

    private final ChatLanguageModel chatLanguageModel;
    private static final String RERANK_PROMPT = """
        你是一个搜索结果相关性评分器。根据用户问题，为每个候选文本片段评分（1-10分，10分最相关）。
        
        问题: {query}
        
        候选文本: {text}
        
        请只返回一个数字1-10，代表相关性分数。
        """;

    public LlmReranker(ChatLanguageModel chatLanguageModel) {
        this.chatLanguageModel = chatLanguageModel;
    }

    @Override
    public List<RetrievedSnippet> rerank(String query, List<RetrievedSnippet> snippets, int topK) {
        if (snippets == null || snippets.isEmpty()) {
            return List.of();
        }

        // Score each snippet using LLM
        Map<RetrievedSnippet, Double> scores = new HashMap<>();
        for (RetrievedSnippet snippet : snippets) {
            try {
                PromptTemplate promptTemplate = PromptTemplate.from(RERANK_PROMPT);
                String prompt = promptTemplate.apply(Map.of(
                    "query", query,
                    "text", snippet.content().substring(0, Math.min(500, snippet.content().length()))
                )).text();

                String response = chatLanguageModel.generate(prompt);
                double score = parseScore(response);
                scores.put(snippet, score);
            } catch (Exception e) {
                // On error, keep original score
                scores.put(snippet, snippet.score());
            }
        }

        // Re-rank by LLM scores
        return scores.entrySet().stream()
                .sorted((e1, e2) -> Double.compare(e2.getValue(), e1.getValue()))
                .limit(Math.max(topK, 1))
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private double parseScore(String response) {
        try {
            String trimmed = response.trim();
            // Extract first number from response
            for (int i = 0; i < trimmed.length(); i++) {
                if (Character.isDigit(trimmed.charAt(i))) {
                    int j = i + 1;
                    while (j < trimmed.length() && Character.isDigit(trimmed.charAt(j))) {
                        j++;
                    }
                    int score = Integer.parseInt(trimmed.substring(i, j));
                    return Math.min(Math.max(score, 1), 10) / 10.0; // Normalize to 0-1
                }
            }
            return 0.5; // Default if no number found
        } catch (Exception e) {
            return 0.5;
        }
    }
}
