package com.example.rag.chat.agent.risk;

import com.example.rag.chat.config.AgentProperties;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class RiskClassifierService {

    private final AgentProperties agentProperties;

    public RiskClassifierService(AgentProperties agentProperties) {
        this.agentProperties = agentProperties;
    }

    public RiskClassification classify(String message) {
        if (!agentProperties.getRiskClassifier().isEnabled()) {
            return RiskClassification.low();
        }
        String normalizedMessage = normalize(message);
        if (normalizedMessage.isBlank()) {
            return RiskClassification.low();
        }

        RiskClassification best = RiskClassification.low();
        for (Map.Entry<String, java.util.List<String>> entry : agentProperties.getRiskClassifier().getHighRiskExamples().entrySet()) {
            for (String example : entry.getValue()) {
                MatchScore score = score(normalizedMessage, normalize(example));
                if (score.confidence() > best.confidence()) {
                    best = score.toClassification(entry.getKey());
                }
            }
        }
        return best;
    }

    private MatchScore score(String message, String example) {
        if (message.contains(example) || example.contains(message)) {
            return new MatchScore(true, false, 0.95, "命中高危样例近似表达");
        }

        Set<String> messageTokens = tokens(message);
        Set<String> exampleTokens = tokens(example);
        if (messageTokens.isEmpty() || exampleTokens.isEmpty()) {
            return MatchScore.low();
        }
        Set<String> intersection = new HashSet<>(messageTokens);
        intersection.retainAll(exampleTokens);
        int minOverlap = Math.max(agentProperties.getRiskClassifier().getMinTokenOverlap(), 1);
        double jaccard = intersection.size() / (double) Math.max(unionSize(messageTokens, exampleTokens), 1);
        if (intersection.size() >= minOverlap && jaccard >= 0.34) {
            return new MatchScore(true, false, Math.min(0.9, 0.5 + jaccard), "高危样例 token 重叠度较高");
        }
        if (intersection.size() >= 1 && hasAmbiguousMarker(message)) {
            return new MatchScore(false, true, Math.min(0.72, 0.42 + jaccard), "疑似高危表达，需人工确认");
        }
        return MatchScore.low();
    }

    private boolean hasAmbiguousMarker(String message) {
        for (String marker : agentProperties.getRiskClassifier().getAmbiguousMarkers()) {
            if (marker != null && !marker.isBlank() && message.contains(normalize(marker))) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> tokens(String text) {
        Set<String> tokens = new HashSet<>();
        String[] terms = {
                "退", "退款", "退钱", "退回", "退货", "寄回", "取消", "不要", "不想要", "停掉",
                "地址", "收货", "配送", "写错", "填错", "修改", "更换", "赔", "赔偿", "补偿", "差价",
                "支付", "付款", "扣款", "重复", "订单", "账号", "账户", "异常", "被盗", "登录"
        };
        for (String term : terms) {
            if (text.contains(term)) {
                tokens.add(term);
            }
        }
        for (String part : text.split("[\\s,，。！？!?;；:：]+")) {
            if (!part.isBlank() && part.length() >= 2) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static int unionSize(Set<String> left, Set<String> right) {
        Set<String> union = new HashSet<>(left);
        union.addAll(right);
        return union.size();
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase()
                .replaceAll("[\\p{Punct}\\s]+", "")
                .trim();
    }

    private record MatchScore(boolean highRisk, boolean ambiguous, double confidence, String reason) {
        static MatchScore low() {
            return new MatchScore(false, false, 0.0, "");
        }

        RiskClassification toClassification(String riskType) {
            if (highRisk) {
                return RiskClassification.high(riskType, confidence, reason);
            }
            if (ambiguous) {
                return RiskClassification.ambiguous(riskType, confidence, reason);
            }
            return RiskClassification.low();
        }
    }
}
