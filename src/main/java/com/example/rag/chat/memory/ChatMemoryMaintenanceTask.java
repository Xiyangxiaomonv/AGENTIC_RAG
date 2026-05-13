package com.example.rag.chat.memory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.example.rag.chat.config.MemoryProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scheduled maintenance task for chat memory
 * - Cleans up expired messages based on TTL
 * - Can be extended for long-term memory summarization
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "memory.enabled", havingValue = "true", matchIfMissing = true)
public class ChatMemoryMaintenanceTask {

    private static final Logger logger = LoggerFactory.getLogger(ChatMemoryMaintenanceTask.class);

    private final ChatMemoryRepository chatMemoryRepository;
    private final MemoryProperties memoryProperties;

    public ChatMemoryMaintenanceTask(ChatMemoryRepository chatMemoryRepository,
                                     MemoryProperties memoryProperties) {
        this.chatMemoryRepository = chatMemoryRepository;
        this.memoryProperties = memoryProperties;
    }

    /**
     * Run TTL cleanup daily at 2 AM
     * Deletes messages older than ttl-days
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void cleanupExpiredMemories() {
        try {
            int ttlDays = Math.max(memoryProperties.getTtlDays(), 1);
            logger.info("Starting memory cleanup: removing messages older than {} days", ttlDays);
            
            int deletedCount = chatMemoryRepository.cleanupExpiredMessages(ttlDays);
            
            logger.info("Memory cleanup completed: {} messages deleted", deletedCount);
        } catch (Exception e) {
            logger.error("Error during memory cleanup", e);
        }
    }

    /**
     * Future enhancement: Summarize old conversations
     * Run weekly to create long-term memory summaries
     * (Not fully implemented - requires LLM integration)
     */
    @Scheduled(cron = "0 0 3 ? * SUN")
    public void summarizeLongTermMemories() {
        try {
            if (!memoryProperties.isLongTermEnabled()) {
                logger.debug("Long-term memory summarization is disabled");
                return;
            }
            
            logger.info("Starting long-term memory summarization (placeholder)");
            // TODO: Implement conversation summarization using LLM
            // 1. Find conversations older than X days but within TTL
            // 2. Call LLM to generate summary
            // 3. Store summary as long-term memory
            
            logger.info("Long-term memory summarization completed");
        } catch (Exception e) {
            logger.error("Error during long-term memory summarization", e);
        }
    }
}
