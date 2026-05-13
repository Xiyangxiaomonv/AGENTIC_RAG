package com.example.rag.chat.agent.risk;

public record RiskClassification(
        boolean highRisk,
        boolean ambiguous,
        String riskType,
        double confidence,
        String reason) {

    public static RiskClassification low() {
        return new RiskClassification(false, false, "none", 0.0, "未命中高危语义");
    }

    public static RiskClassification high(String riskType, double confidence, String reason) {
        return new RiskClassification(true, false, riskType, confidence, reason);
    }

    public static RiskClassification ambiguous(String riskType, double confidence, String reason) {
        return new RiskClassification(false, true, riskType, confidence, reason);
    }

    public boolean shouldHandoff() {
        return highRisk || ambiguous;
    }
}
