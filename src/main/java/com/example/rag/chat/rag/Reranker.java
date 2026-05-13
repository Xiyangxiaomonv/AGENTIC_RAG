package com.example.rag.chat.rag;

import java.util.List;

/**
 * Reranker interface for re-ranking retrieved snippets
 * Reranking improves retrieval quality by re-ordering snippets
 * based on relevance to the query using more expensive models
 */
public interface Reranker {

    /**
     * Re-rank snippets based on relevance to query
     * @param query user question
     * @param snippets initially retrieved snippets
     * @param topK keep only top-K after reranking
     * @return reranked snippets
     */
    List<RetrievedSnippet> rerank(String query, List<RetrievedSnippet> snippets, int topK);
}
