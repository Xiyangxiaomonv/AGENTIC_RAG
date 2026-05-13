package com.example.rag.chat.rag;

import java.util.List;

public interface RagRetriever {

    List<RetrievedSnippet> retrieve(String query, int topK, double minScore);
}
