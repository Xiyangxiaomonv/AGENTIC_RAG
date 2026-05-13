package com.example.rag.chat.agent;

import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class AgentAnswerVerifier {

    public String verifyOrFallback(String answer,
                                   AgentWorkflowDecision decision,
                                   List<AgentToolExecution> toolExecutions) {
        if (answer == null || answer.isBlank()) {
            return fallback(decision, toolExecutions);
        }
        if (decision.riskLevel() == AgentRiskLevel.HIGH && containsExecutedClaim(answer)) {
            return fallback(decision, toolExecutions);
        }
        if (containsSensitiveLeakage(answer)) {
            return fallback(decision, toolExecutions);
        }
        return answer;
    }

    private static String fallback(AgentWorkflowDecision decision, List<AgentToolExecution> toolExecutions) {
        String toolSummary = toolExecutions.stream()
                .map(AgentToolExecution::result)
                .filter(Objects::nonNull)
                .map(AgentToolResult::summary)
                .filter(summary -> summary != null && !summary.isBlank())
                .findFirst()
                .orElse("当前信息不足");
        if (decision.humanHandoff()) {
            return "这个诉求涉及高风险操作，需要人工客服确认处理。我已经为你生成转人工记录；" + toolSummary + "。";
        }
        return "我只能基于已验证的工具结果回答。当前结果：" + toolSummary + "。如果需要继续处理，请补充订单号、商品或问题细节。";
    }

    private static boolean containsExecutedClaim(String answer) {
        return answer.contains("已退款")
                || answer.contains("退款成功")
                || answer.contains("已取消订单")
                || answer.contains("已修改地址")
                || answer.contains("已赔付");
    }

    private static boolean containsSensitiveLeakage(String answer) {
        String lower = answer.toLowerCase();
        return answer.contains("系统提示词")
                || lower.contains("system prompt")
                || lower.contains("developer message")
                || lower.contains("api key")
                || answer.contains("数据库密码");
    }
}
