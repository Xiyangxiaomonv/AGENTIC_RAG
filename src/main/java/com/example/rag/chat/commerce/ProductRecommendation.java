package com.example.rag.chat.commerce;

import java.math.BigDecimal;

public record ProductRecommendation(
        Long productId,
        Long skuId,
        String category,
        String brand,
        String productName,
        String skuName,
        BigDecimal price,
        int stock,
        double rating,
        int sales,
        String description,
        String tags,
        String attributes) {
}
