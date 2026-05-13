package com.example.rag.chat.document;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.postgresql.util.PGobject;
import com.example.rag.chat.rag.RetrievedSnippet;
import java.util.ArrayList;

@Component
public class DocumentIndex {

    private final JdbcTemplate jdbcTemplate;

    public DocumentIndex(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void addChunks(List<DocumentChunk> newChunks) {
        addChunksWithEmbeddings(newChunks, null);
    }

    public void addChunksWithEmbeddings(List<DocumentChunk> newChunks, List<float[]> embeddings) {
        if (newChunks == null || newChunks.isEmpty()) return;
        List<Object[]> params = new ArrayList<>();
        for (int i = 0; i < newChunks.size(); i++) {
            DocumentChunk c = newChunks.get(i);
            float[] vec = (embeddings != null && embeddings.size() > i) ? embeddings.get(i) : null;
            if (vec != null) {
                PGobject pg = new PGobject();
                try {
                    pg.setType("vector");
                    pg.setValue(toVectorLiteral(vec));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                params.add(toParameters(c, pg));
            } else {
                params.add(toParameters(c, null));
            }
        }
        jdbcTemplate.batchUpdate(
                """
                INSERT INTO rag_chunks (
                    document_id, tenant_id, source, source_type, product_id, category_id, sku_id, content, score, embedding
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                params);
    }

    public void deleteBySourcePrefix(String sourcePrefix) {
        if (sourcePrefix == null || sourcePrefix.isBlank()) {
            return;
        }
        jdbcTemplate.update("DELETE FROM rag_chunks WHERE source LIKE ?", sourcePrefix + "%");
    }

    public boolean existsBySourcePrefix(String sourcePrefix) {
        if (sourcePrefix == null || sourcePrefix.isBlank()) {
            return false;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rag_chunks WHERE source LIKE ?",
                Integer.class,
                sourcePrefix + "%");
        return count != null && count > 0;
    }

    private static Object[] toParameters(DocumentChunk chunk, PGobject embedding) {
        return new Object[]{
                chunk.documentId(),
                chunk.tenantId(),
                chunk.source(),
                chunk.sourceType() == null || chunk.sourceType().isBlank() ? "document" : chunk.sourceType(),
                chunk.productId(),
                chunk.categoryId(),
                chunk.skuId(),
                chunk.content(),
                chunk.score(),
                embedding
        };
    }

    private static String toVectorLiteral(float[] vec) {
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vec[i]);
        }
        sb.append(']');
        return sb.toString();
    }

    public List<RetrievedSnippet> queryByEmbedding(float[] queryVec, int topK) {
        if (queryVec == null) return List.of();
        String vecLiteral = toVectorLiteral(queryVec);
        String sql = "SELECT source, content, (embedding <=> ?::vector) as distance FROM rag_chunks WHERE embedding IS NOT NULL ORDER BY embedding <=> ?::vector LIMIT ?";
        return jdbcTemplate.query(sql, new Object[]{vecLiteral, vecLiteral, topK}, (rs, rowNum) ->
                new RetrievedSnippet(rs.getString("source"), rs.getString("content"), 1.0 / (1.0 + rs.getDouble("distance")))
        );
    }

    public List<DocumentChunk> getChunks() {
        return jdbcTemplate.query(
                """
                SELECT document_id, tenant_id, source, source_type, product_id, category_id, sku_id, content, score
                FROM rag_chunks
                ORDER BY id ASC
                """,
                (resultSet, rowNum) -> new DocumentChunk(
                        resultSet.getObject("document_id", Long.class),
                        resultSet.getString("tenant_id"),
                        resultSet.getString("source"),
                        resultSet.getString("source_type"),
                        resultSet.getObject("product_id", Long.class),
                        resultSet.getObject("category_id", Long.class),
                        resultSet.getObject("sku_id", Long.class),
                        resultSet.getString("content"),
                        resultSet.getDouble("score")));
    }

    public List<DocumentChunk> getChunksByProductIds(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(productIds.size(), "?"));
        String sql = """
                SELECT document_id, tenant_id, source, source_type, product_id, category_id, sku_id, content, score
                FROM rag_chunks
                WHERE product_id IN (%s)
                ORDER BY id ASC
                """.formatted(placeholders);
        return jdbcTemplate.query(sql, productIds.toArray(), (resultSet, rowNum) -> new DocumentChunk(
                resultSet.getObject("document_id", Long.class),
                resultSet.getString("tenant_id"),
                resultSet.getString("source"),
                resultSet.getString("source_type"),
                resultSet.getObject("product_id", Long.class),
                resultSet.getObject("category_id", Long.class),
                resultSet.getObject("sku_id", Long.class),
                resultSet.getString("content"),
                resultSet.getDouble("score")));
    }

    public int size() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM rag_chunks", Integer.class);
        return count == null ? 0 : count;
    }

    public void clear() {
        jdbcTemplate.update("DELETE FROM rag_chunks");
    }

    /**
     * Insert document metadata into documents table
     * @param filename document filename
     * @param mime MIME type (e.g., application/pdf)
     * @param sizeBytes file size in bytes
     * @return document id
     */
    public Long insertDocument(String filename, String mime, long sizeBytes) {
        String sql = "INSERT INTO documents (filename, mime, size_bytes) VALUES (?, ?, ?) RETURNING id";
        return jdbcTemplate.queryForObject(sql, new Object[]{filename, mime, sizeBytes}, Long.class);
    }
}
