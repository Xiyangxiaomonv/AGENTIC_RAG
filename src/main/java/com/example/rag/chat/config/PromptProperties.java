package com.example.rag.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "prompt")
public class PromptProperties {

    private boolean guardrailEnabled;
    private String version;
    private String systemInstruction;
    private String answerStyle;
    private String noEvidenceReply;

    public boolean isGuardrailEnabled() {
        return guardrailEnabled;
    }

    public void setGuardrailEnabled(boolean guardrailEnabled) {
        this.guardrailEnabled = guardrailEnabled;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getSystemInstruction() {
        return systemInstruction;
    }

    public void setSystemInstruction(String systemInstruction) {
        this.systemInstruction = systemInstruction;
    }

    public String getAnswerStyle() {
        return answerStyle;
    }

    public void setAnswerStyle(String answerStyle) {
        this.answerStyle = answerStyle;
    }

    public String getNoEvidenceReply() {
        return noEvidenceReply;
    }

    public void setNoEvidenceReply(String noEvidenceReply) {
        this.noEvidenceReply = noEvidenceReply;
    }
}
