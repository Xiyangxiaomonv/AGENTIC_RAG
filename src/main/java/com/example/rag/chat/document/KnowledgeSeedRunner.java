package com.example.rag.chat.document;

import com.example.rag.chat.config.KnowledgeSeedProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(-10)
public class KnowledgeSeedRunner implements ApplicationRunner {

    private static final String RESOURCE_SOURCE_PREFIX = "seed/resource/";
    private static final String GENERATED_PRODUCT_SOURCE_PREFIX = "commerce/generated/product/";
    private static final String SEED_PRODUCT_SOURCE_PREFIX = "commerce/product/";

    private final KnowledgeSeedProperties properties;
    private final ResourceLoader resourceLoader;
    private final DocumentIngestionService ingestionService;
    private final DocumentIndex documentIndex;
    private final JdbcTemplate jdbcTemplate;

    public KnowledgeSeedRunner(KnowledgeSeedProperties properties,
                               ResourceLoader resourceLoader,
                               DocumentIngestionService ingestionService,
                               DocumentIndex documentIndex,
                               JdbcTemplate jdbcTemplate) {
        this.properties = properties;
        this.resourceLoader = resourceLoader;
        this.ingestionService = ingestionService;
        this.documentIndex = documentIndex;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }
        seedResourceKnowledge();
        if (properties.isGeneratedProductKnowledgeEnabled()) {
            seedProductKnowledge();
        }
    }

    private void seedResourceKnowledge() {
        if (properties.isRebuildOnStart()) {
            documentIndex.deleteBySourcePrefix(RESOURCE_SOURCE_PREFIX);
            documentIndex.deleteBySourcePrefix("agent/policy/");
        } else if (documentIndex.existsBySourcePrefix(RESOURCE_SOURCE_PREFIX)) {
            return;
        }
        for (String location : properties.getResourceLocations()) {
            Resource resource = resourceLoader.getResource(location);
            if (!resource.exists()) {
                continue;
            }
            try {
                String content = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                String filename = resource.getFilename() == null ? sanitize(location) : resource.getFilename();
                String source = RESOURCE_SOURCE_PREFIX + filename;
                List<DocumentChunk> chunks = ingestionService.splitIntoChunks(
                        null,
                        source,
                        "seed-document",
                        content,
                        properties.getResourceChunkSize(),
                        properties.getResourceChunkOverlap());
                ingestionService.ingestChunks(source, chunks, properties.isEmbeddingEnabled());
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to load seed knowledge resource: " + location, exception);
            }
        }
    }

    private void seedProductKnowledge() {
        if (properties.isRebuildOnStart()) {
            documentIndex.deleteBySourcePrefix(SEED_PRODUCT_SOURCE_PREFIX);
            documentIndex.deleteBySourcePrefix(GENERATED_PRODUCT_SOURCE_PREFIX);
        } else if (documentIndex.existsBySourcePrefix(GENERATED_PRODUCT_SOURCE_PREFIX)) {
            return;
        }

        List<DocumentChunk> chunks = jdbcTemplate.query(
                """
                SELECT p.id AS product_id,
                       p.category_id,
                       s.id AS sku_id,
                       p.brand,
                       p.name AS product_name,
                       s.sku_name,
                       s.price,
                       s.stock,
                       p.rating,
                       p.sales,
                       p.description,
                       p.tags,
                       s.attributes::text AS attributes,
                       CASE WHEN p.brand LIKE 'DemoBrand%%'
                            THEN 'commerce/generated/product/'
                            ELSE 'commerce/product/'
                       END AS source_prefix
                FROM commerce_products p
                JOIN commerce_skus s ON s.product_id = p.id
                WHERE p.status = 'ACTIVE'
                ORDER BY p.id ASC, s.id ASC
                LIMIT ?
                """,
                (resultSet, rowNum) -> new DocumentChunk(
                        null,
                        null,
                        resultSet.getString("source_prefix")
                                + resultSet.getLong("product_id")
                                + "/sku/"
                                + resultSet.getLong("sku_id"),
                        "product",
                        resultSet.getLong("product_id"),
                        resultSet.getObject("category_id", Long.class),
                        resultSet.getLong("sku_id"),
                        "商品：" + resultSet.getString("brand") + " " + resultSet.getString("product_name")
                                + "；SKU：" + resultSet.getString("sku_name")
                                + "；价格：" + resultSet.getBigDecimal("price")
                                + " 元；库存：" + resultSet.getInt("stock")
                                + "；评分：" + resultSet.getDouble("rating")
                                + "；销量：" + resultSet.getInt("sales")
                                + "；说明：" + nullToEmpty(resultSet.getString("description"))
                                + "；标签：" + nullToEmpty(resultSet.getString("tags"))
                                + "；规格：" + resultSet.getString("attributes"),
                        1.0),
                Math.max(properties.getGeneratedProductLimit(), 1));
        ingestionService.ingestChunks(
                "generated-product-knowledge",
                chunks,
                properties.isEmbeddingEnabled());
    }

    private static String sanitize(String value) {
        return value == null ? "unknown.md" : value.replaceAll("[^A-Za-z0-9._-]", "-");
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
