package com.example.rag.chat.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "knowledge-seed")
public class KnowledgeSeedProperties {

    private boolean enabled = true;
    private boolean rebuildOnStart = true;
    private boolean embeddingEnabled = false;
    private boolean generatedProductKnowledgeEnabled = true;
    private int generatedProductLimit = 1_000;
    private int resourceChunkSize = 320;
    private int resourceChunkOverlap = 40;
    private List<String> resourceLocations = new ArrayList<>(List.of(
            "classpath:seed-knowledge/agent-policies.md",
            "classpath:seed-knowledge/ecommerce-guides.md"));

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isRebuildOnStart() {
        return rebuildOnStart;
    }

    public void setRebuildOnStart(boolean rebuildOnStart) {
        this.rebuildOnStart = rebuildOnStart;
    }

    public boolean isEmbeddingEnabled() {
        return embeddingEnabled;
    }

    public void setEmbeddingEnabled(boolean embeddingEnabled) {
        this.embeddingEnabled = embeddingEnabled;
    }

    public boolean isGeneratedProductKnowledgeEnabled() {
        return generatedProductKnowledgeEnabled;
    }

    public void setGeneratedProductKnowledgeEnabled(boolean generatedProductKnowledgeEnabled) {
        this.generatedProductKnowledgeEnabled = generatedProductKnowledgeEnabled;
    }

    public int getGeneratedProductLimit() {
        return generatedProductLimit;
    }

    public void setGeneratedProductLimit(int generatedProductLimit) {
        this.generatedProductLimit = generatedProductLimit;
    }

    public int getResourceChunkSize() {
        return resourceChunkSize;
    }

    public void setResourceChunkSize(int resourceChunkSize) {
        this.resourceChunkSize = resourceChunkSize;
    }

    public int getResourceChunkOverlap() {
        return resourceChunkOverlap;
    }

    public void setResourceChunkOverlap(int resourceChunkOverlap) {
        this.resourceChunkOverlap = resourceChunkOverlap;
    }

    public List<String> getResourceLocations() {
        return resourceLocations;
    }

    public void setResourceLocations(List<String> resourceLocations) {
        this.resourceLocations = resourceLocations == null ? new ArrayList<>() : resourceLocations;
    }
}
