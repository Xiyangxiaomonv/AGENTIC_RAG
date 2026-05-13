package com.example.rag.chat.agent.risk;

import com.example.rag.chat.config.AgentProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskClassifierServiceTests {

    private final RiskClassifierService classifier = new RiskClassifierService(new AgentProperties());

    @Test
    void classifyShouldDetectRefundParaphrase() {
        RiskClassification result = classifier.classify("这东西我不太想要了，钱能不能退回来");

        assertTrue(result.shouldHandoff());
        assertTrue(result.highRisk());
    }

    @Test
    void classifyShouldDetectAddressChangeParaphrase() {
        RiskClassification result = classifier.classify("收货地方写错了，帮我处理一下");

        assertTrue(result.shouldHandoff());
    }

    @Test
    void classifyShouldIgnoreLowRiskProductQuestion() {
        RiskClassification result = classifier.classify("预算 300 推荐一款通勤耳机");

        assertFalse(result.shouldHandoff());
    }
}
