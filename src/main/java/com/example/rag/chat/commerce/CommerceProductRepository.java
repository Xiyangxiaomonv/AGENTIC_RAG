package com.example.rag.chat.commerce;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CommerceProductRepository {

    private final JdbcTemplate jdbcTemplate;

    public CommerceProductRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ProductRecommendation> searchCandidates(String query, int limit) {
        String normalized = query == null ? "" : query.trim();
        List<String> terms = extractSearchTerms(normalized);
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder("""
                SELECT p.id AS product_id,
                       s.id AS sku_id,
                       c.name AS category,
                       p.brand,
                       p.name AS product_name,
                       s.sku_name,
                       s.price,
                       s.stock,
                       p.rating,
                       p.sales,
                       p.description,
                       p.tags,
                       s.attributes::text AS attributes
                FROM commerce_products p
                JOIN commerce_skus s ON s.product_id = p.id
                LEFT JOIN commerce_categories c ON c.id = p.category_id
                WHERE p.status = 'ACTIVE'
                  AND s.stock > 0
                """);

        if (!terms.isEmpty()) {
            sql.append(" AND (");
            for (int termIndex = 0; termIndex < terms.size(); termIndex++) {
                if (termIndex > 0) {
                    sql.append(" OR ");
                }
                sql.append("""
                        (
                            p.name ILIKE ?
                            OR p.brand ILIKE ?
                            OR p.description ILIKE ?
                            OR p.tags ILIKE ?
                            OR c.name ILIKE ?
                        )
                        """);
                String pattern = "%" + terms.get(termIndex) + "%";
                for (int i = 0; i < 5; i++) {
                    params.add(pattern);
                }
            }
            sql.append(") ");
        }

        Integer maxBudget = extractBudget(normalized);
        if (maxBudget != null) {
            sql.append(" AND s.price <= ? ");
            params.add(maxBudget);
        }

        sql.append("""
                ORDER BY p.rating DESC, p.sales DESC, s.price ASC
                LIMIT ?
                """);
        params.add(Math.max(limit, 1));

        return jdbcTemplate.query(sql.toString(), params.toArray(), (rs, rowNum) -> new ProductRecommendation(
                rs.getLong("product_id"),
                rs.getLong("sku_id"),
                rs.getString("category"),
                rs.getString("brand"),
                rs.getString("product_name"),
                rs.getString("sku_name"),
                rs.getBigDecimal("price"),
                rs.getInt("stock"),
                rs.getDouble("rating"),
                rs.getInt("sales"),
                rs.getString("description"),
                rs.getString("tags"),
                rs.getString("attributes")));
    }

    private static List<String> extractSearchTerms(String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        List<String> terms = new ArrayList<>();
        String[] knownTerms = {
                "蓝牙耳机", "耳机", "降噪", "续航", "学生", "通勤", "游戏",
                "手机", "智能手机", "电脑", "笔记本", "轻薄", "办公", "编程"
        };
        for (String term : knownTerms) {
            if (query.contains(term)) {
                terms.add(term);
            }
        }
        String cleaned = query
                .replaceAll("\\d{2,6}\\s*(元|块|以内|以下|预算)?", " ")
                .replaceAll("[，。！？、,.!?]", " ")
                .trim();
        for (String token : cleaned.split("\\s+")) {
            if (token.length() >= 2 && terms.stream().noneMatch(token::contains)) {
                terms.add(token);
            }
        }
        return terms.stream().distinct().limit(6).toList();
    }

    public List<ProductRecommendation> findByProductIds(List<Long> productIds, int limit) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(productIds.size(), "?"));
        String sql = """
                SELECT p.id AS product_id,
                       s.id AS sku_id,
                       c.name AS category,
                       p.brand,
                       p.name AS product_name,
                       s.sku_name,
                       s.price,
                       s.stock,
                       p.rating,
                       p.sales,
                       p.description,
                       p.tags,
                       s.attributes::text AS attributes
                FROM commerce_products p
                JOIN commerce_skus s ON s.product_id = p.id
                LEFT JOIN commerce_categories c ON c.id = p.category_id
                WHERE p.id IN (%s)
                  AND p.status = 'ACTIVE'
                ORDER BY p.rating DESC, p.sales DESC, s.price ASC
                LIMIT ?
                """.formatted(placeholders);

        List<Object> params = new ArrayList<>(productIds);
        params.add(Math.max(limit, 1));
        return jdbcTemplate.query(sql, params.toArray(), (rs, rowNum) -> new ProductRecommendation(
                rs.getLong("product_id"),
                rs.getLong("sku_id"),
                rs.getString("category"),
                rs.getString("brand"),
                rs.getString("product_name"),
                rs.getString("sku_name"),
                rs.getBigDecimal("price"),
                rs.getInt("stock"),
                rs.getDouble("rating"),
                rs.getInt("sales"),
                rs.getString("description"),
                rs.getString("tags"),
                rs.getString("attributes")));
    }

    private static Integer extractBudget(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(\\d{2,6})\\s*(元|块|以内|以下|预算)?")
                .matcher(query);
        Integer budget = null;
        while (matcher.find()) {
            int value = Integer.parseInt(matcher.group(1));
            String suffix = matcher.group(2);
            if (suffix != null || query.contains("预算") || query.contains("以内") || query.contains("以下")) {
                budget = value;
            }
        }
        return budget;
    }
}
