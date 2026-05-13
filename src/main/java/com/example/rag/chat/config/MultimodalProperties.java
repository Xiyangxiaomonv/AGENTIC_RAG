package com.example.rag.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "multimodal")
public class MultimodalProperties {

    private boolean visionEnabled = true;
    private String visionModel = "qwen-vl-max";
    private String visionPrompt = "请提取图片中的关键信息与可读文字，输出结构化中文摘要。";
    private int visionTimeoutSeconds = 30;
    private int visionMaxRetries = 2;
    private long visionRetryBackoffMs = 300;

    public boolean isVisionEnabled() {
        return visionEnabled;
    }

    public void setVisionEnabled(boolean visionEnabled) {
        this.visionEnabled = visionEnabled;
    }

    public String getVisionModel() {
        return visionModel;
    }

    public void setVisionModel(String visionModel) {
        this.visionModel = visionModel;
    }

    public String getVisionPrompt() {
        return visionPrompt;
    }

    public void setVisionPrompt(String visionPrompt) {
        this.visionPrompt = visionPrompt;
    }

    public int getVisionTimeoutSeconds() {
        return visionTimeoutSeconds;
    }

    public void setVisionTimeoutSeconds(int visionTimeoutSeconds) {
        this.visionTimeoutSeconds = visionTimeoutSeconds;
    }

    public int getVisionMaxRetries() {
        return visionMaxRetries;
    }

    public void setVisionMaxRetries(int visionMaxRetries) {
        this.visionMaxRetries = visionMaxRetries;
    }

    public long getVisionRetryBackoffMs() {
        return visionRetryBackoffMs;
    }

    public void setVisionRetryBackoffMs(long visionRetryBackoffMs) {
        this.visionRetryBackoffMs = visionRetryBackoffMs;
    }
}
