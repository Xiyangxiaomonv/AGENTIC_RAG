package com.example.rag.chat.rag;

import com.example.rag.chat.document.DocumentIndex;
import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.embeddings.EmbeddingService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Primary;
import org.springframework.beans.factory.ObjectProvider;

@Component
@Primary
public class CompositeRagRetriever implements RagRetriever {

    private final RagProperties ragProperties;
    private final DocumentIndex documentIndex;
    private final EmbeddingService embeddingService;
    private final ObjectProvider<Reranker> rerankerProvider;

    public CompositeRagRetriever(RagProperties ragProperties,
                                 DocumentIndex documentIndex,
                                 EmbeddingService embeddingService,
                                 ObjectProvider<Reranker> rerankerProvider) {
        this.ragProperties = ragProperties;
        this.documentIndex = documentIndex;
        this.embeddingService = embeddingService;
        this.rerankerProvider = rerankerProvider;
    }

    @Override
    public List<RetrievedSnippet> retrieve(String query, int topK, double minScore) {
        List<RetrievedSnippet> results = new ArrayList<>();
        if (query == null || query.isBlank()) return List.of();

        // seed snippets
        results.addAll(ragProperties.getSeedSnippets().stream()
                .map(s -> new RetrievedSnippet(defaultSource(s.getSource()), s.getContent(), score(query, s.getContent())))
                .collect(Collectors.toList()));

        // vector retrieval
        try {
            float[] qvec = embeddingService.embed(query);
            if (qvec != null) {
                results.addAll(documentIndex.queryByEmbedding(qvec, topK));
            }
        } catch (Exception ignored) {
        }

        // fallback keyword/char retrieval
        results.addAll(documentIndex.getChunks().stream()
                .map(c -> new RetrievedSnippet(c.source(), c.content(), score(query, c.content())))
                .collect(Collectors.toList()));

        List<RetrievedSnippet> filtered = deduplicate(results).stream()
                .filter(r -> r.content() != null && !r.content().isBlank())
                .filter(r -> r.score() >= minScore)
                .sorted(Comparator.comparingDouble(RetrievedSnippet::score).reversed())
                .collect(Collectors.toList());

        Reranker reranker = rerankerProvider.getIfAvailable();
        if (ragProperties.isRerankEnabled() && reranker != null) {
            filtered = reranker.rerank(query, filtered, topK);
        } else {
            filtered = filtered.stream()
                    .limit(Math.max(topK, 1))
                    .collect(Collectors.toList());
        }

        return filtered;
    }

    private static List<RetrievedSnippet> deduplicate(List<RetrievedSnippet> snippets) {
        LinkedHashMap<String, RetrievedSnippet> bySourceAndContent = new LinkedHashMap<>();
        for (RetrievedSnippet snippet : snippets) {
            if (snippet == null) {
                continue;
            }
            String key = normalizeKey(snippet.source()) + "|" + normalizeKey(snippet.content());
            RetrievedSnippet current = bySourceAndContent.get(key);
            if (current == null || snippet.score() > current.score()) {
                bySourceAndContent.put(key, snippet);
            }
        }
        return new ArrayList<>(bySourceAndContent.values());
    }

    private static String normalizeKey(String value) {
        return java.util.Objects.toString(value, "").trim().toLowerCase();
    }

    private static String defaultSource(String source) {
        return (source == null || source.isBlank()) ? "unknown-source" : source;
    }

    private static double score(String query, String content) {
        String q = normalize(query);
        String c = normalize(content);
        if (q.isBlank() || c.isBlank()) {
            return 0.0;
        }

        long overlap = q.chars().mapToObj(ch -> (char) ch).filter(ch -> c.indexOf(ch) >= 0).count();
        double base = (double) overlap / (double) q.length();
        if (c.contains(q)) {
            return Math.min(1.0, base + 0.4);
        }
        return Math.min(1.0, base);
    }

    private static String normalize(String text) {
        return java.util.Objects.toString(text, "")
                .toLowerCase()
                .replaceAll("\\s+", "")
                .replaceAll("[^\\p{IsAlphabetic}\\p{IsDigit}\\p{IsHan}]", "");
    }
}
