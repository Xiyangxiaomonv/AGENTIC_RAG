package com.example.rag.chat.rag;

import com.example.rag.chat.document.DocumentIndex;
import com.example.rag.chat.document.DocumentChunk;
import com.example.rag.chat.config.RagProperties;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class InMemoryRagRetriever implements RagRetriever {

    private final RagProperties ragProperties;
    private final DocumentIndex documentIndex;

    public InMemoryRagRetriever(RagProperties ragProperties, DocumentIndex documentIndex) {
        this.ragProperties = ragProperties;
        this.documentIndex = documentIndex;
    }

    @Override
    public List<RetrievedSnippet> retrieve(String query, int topK, double minScore) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        return java.util.stream.Stream.concat(
                ragProperties.getSeedSnippets().stream()
                    .map(snippet -> new RetrievedSnippet(
                        defaultSource(snippet.getSource()),
                        snippet.getContent(),
                        score(query, snippet.getContent()))),
                documentIndex.getChunks().stream()
                    .map(chunk -> new RetrievedSnippet(chunk.source(), chunk.content(), score(query, chunk.content()))))
                .filter(snippet -> snippet.content() != null && !snippet.content().isBlank())
                .filter(snippet -> snippet.score() >= minScore)
                .sorted(Comparator.comparingDouble(RetrievedSnippet::score).reversed())
                .limit(Math.max(topK, 1))
                .collect(Collectors.toList());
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
        return Objects.toString(text, "")
                .toLowerCase()
                .replaceAll("\\s+", "")
                .replaceAll("[^\\p{IsAlphabetic}\\p{IsDigit}\\p{IsHan}]", "");
    }
}
