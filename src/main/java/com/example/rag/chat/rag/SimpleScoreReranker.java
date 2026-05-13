package com.example.rag.chat.rag;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Simple reranker based on similarity scores
 * Orders snippets by relevance score in descending order
 * 
 * For production use cases, consider:
 * - BGE Reranker (open-source, self-hosted)
 * - Cohere Rerank API (commercial, cloud-hosted)
 * - jina-reranker (embedding-based)
 * - LLM-based reranking (cross-encoder style)
 */
@Component
@ConditionalOnProperty(name = "rag.rerank-provider", havingValue = "simple", matchIfMissing = true)
public class SimpleScoreReranker implements Reranker {

    @Override
    public List<RetrievedSnippet> rerank(String query, List<RetrievedSnippet> snippets, int topK) {
        if (snippets == null || snippets.isEmpty()) {
            return List.of();
        }

        return snippets.stream()
                .sorted((s1, s2) -> Double.compare(s2.score(), s1.score())) // Descending order
                .limit(Math.max(topK, 1))
                .collect(Collectors.toList());
    }
}
