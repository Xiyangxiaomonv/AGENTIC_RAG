package com.example.rag.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "memory")
public class MemoryProperties {

    private boolean enabled;
    private int shortTermWindow;
    private boolean longTermEnabled;
    private String store;
    private int ttlDays;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getShortTermWindow() {
        return shortTermWindow;
    }

    public void setShortTermWindow(int shortTermWindow) {
        this.shortTermWindow = shortTermWindow;
    }

    public boolean isLongTermEnabled() {
        return longTermEnabled;
    }

    public void setLongTermEnabled(boolean longTermEnabled) {
        this.longTermEnabled = longTermEnabled;
    }

    public String getStore() {
        return store;
    }

    public void setStore(String store) {
        this.store = store;
    }

    public int getTtlDays() {
        return ttlDays;
    }

    public void setTtlDays(int ttlDays) {
        this.ttlDays = ttlDays;
    }
}
