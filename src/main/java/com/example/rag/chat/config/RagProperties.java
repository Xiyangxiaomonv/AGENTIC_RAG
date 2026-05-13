package com.example.rag.chat.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    private boolean enabled;
    private int topK;
    private double minScore;
    private int chunkSize;
    private int chunkOverlap;
    private boolean citationEnabled;
    private boolean rerankEnabled;
    private String rerankProvider = "simple"; // simple or llm
    private List<SeedSnippet> seedSnippets = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getTopK() {
        return topK;
    }

    public void setTopK(int topK) {
        this.topK = topK;
    }

    public double getMinScore() {
        return minScore;
    }

    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }

    public int getChunkSize() {
        return chunkSize;
    }

    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    public int getChunkOverlap() {
        return chunkOverlap;
    }

    public void setChunkOverlap(int chunkOverlap) {
        this.chunkOverlap = chunkOverlap;
    }

    public boolean isCitationEnabled() {
        return citationEnabled;
    }

    public void setCitationEnabled(boolean citationEnabled) {
        this.citationEnabled = citationEnabled;
    }

    public boolean isRerankEnabled() {
        return rerankEnabled;
    }

    public void setRerankEnabled(boolean rerankEnabled) {
        this.rerankEnabled = rerankEnabled;
    }

    public String getRerankProvider() {
        return rerankProvider;
    }

    public void setRerankProvider(String rerankProvider) {
        this.rerankProvider = rerankProvider;
    }

    public List<SeedSnippet> getSeedSnippets() {
        return seedSnippets;
    }

    public void setSeedSnippets(List<SeedSnippet> seedSnippets) {
        this.seedSnippets = seedSnippets;
    }

    public static class SeedSnippet {

        private String source;
        private String content;

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }
    }
}
