package com.example.rag.chat.agent;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class AgentSlotMemoryService {

    private final Map<String, PendingSlot> pendingSlots = new ConcurrentHashMap<>();

    public String normalizeMessage(String userId, String sessionId, String message) {
        String key = key(userId, sessionId);
        PendingSlot pendingSlot = pendingSlots.get(key);
        if (pendingSlot == null || pendingSlot.workflowType() != AgentWorkflowType.ORDER_QUERY_WORKFLOW) {
            return message;
        }
        String orderNo = AgentOrderNumberExtractor.extract(message);
        if (orderNo == null || orderNo.isBlank()) {
            return message;
        }
        pendingSlots.remove(key);
        return "帮我查询订单 " + orderNo + " 的物流和状态";
    }

    public void waitForOrderNo(String userId, String sessionId, String originalMessage) {
        pendingSlots.put(key(userId, sessionId), new PendingSlot(
                AgentWorkflowType.ORDER_QUERY_WORKFLOW,
                "orderNo",
                originalMessage,
                Instant.now()));
    }

    private static String key(String userId, String sessionId) {
        return userId + "::" + sessionId;
    }

    private record PendingSlot(
            AgentWorkflowType workflowType,
            String slotName,
            String originalMessage,
            Instant createdAt) {
    }
}
