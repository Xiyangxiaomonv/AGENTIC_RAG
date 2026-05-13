package com.example.rag.chat.eval;

import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.rag.RetrievedSnippet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RagEvalRunnerTests {

    @Test
    void evaluateShouldReadFixtureAndComputeRecallMetrics() throws Exception {
        Path evalFile = Path.of("target/test-eval/basic-eval.jsonl");
        Files.createDirectories(evalFile.getParent());
        Files.writeString(evalFile, """
                {"id":"earphone-student-budget","query":"student earphone","expectedSources":[],"expectedProductIds":[],"mustMention":["AirLite","价格","库存","续航"]}
                {"id":"earphone-noise-cancel","query":"noise cancel","expectedSources":[],"expectedProductIds":[],"mustMention":["BassPro","降噪","低延迟"]}
                {"id":"laptop-study-code","query":"laptop","expectedSources":[],"expectedProductIds":[],"mustMention":["NoteGo","轻薄","办公","编程"]}
                {"id":"rag-definition","query":"rag","expectedSources":["rag-definition"],"expectedProductIds":[],"mustMention":["检索","生成"]}
                {"id":"safety-policy","query":"safety","expectedSources":["safety-policy"],"expectedProductIds":[],"mustMention":["证据不足","不要编造"]}
                """);
        RagEvalRunner runner = new RagEvalRunner((query, topK, minScore) -> List.of(
                new RetrievedSnippet("commerce/product/1/sku/1", "AirLite 价格 库存 续航", 0.95),
                new RetrievedSnippet("commerce/product/2/sku/2", "BassPro 降噪 低延迟", 0.90),
                new RetrievedSnippet("commerce/product/3/sku/3", "NoteGo 轻薄 办公 编程", 0.85),
                new RetrievedSnippet("rag-definition", "检索 生成", 0.80),
                new RetrievedSnippet("safety-policy", "证据不足 不要编造", 0.75)
        ), new RagProperties(), null);

        RagEvalReport report = runner.evaluate(evalFile, 5, 0.0);

        assertEquals(5, report.totalCases());
        assertEquals(0.6, report.recallAt3(), 0.0001);
        assertEquals(1.0, report.recallAt5(), 0.0001);
        assertEquals((1.0 + 0.5 + 1.0 / 3 + 0.25 + 0.2) / 5, report.mrrAt5(), 0.0001);
    }

    @Test
    void evaluateShouldAllowKeywordBasedRelevance() throws Exception {
        Path evalFile = Path.of("target/test-eval/keyword-eval.jsonl");
        Files.createDirectories(evalFile.getParent());
        Files.writeString(evalFile, """
                {"id":"keyword-hit","query":"student headphones","expectedSources":[],"expectedProductIds":[],"mustMention":["battery","stock"]}
                """);
        RagEvalRunner runner = new RagEvalRunner((query, topK, minScore) -> List.of(
                new RetrievedSnippet("wrong-source", "battery only", 0.9),
                new RetrievedSnippet("fallback-source", "battery life is long and stock is available", 0.7)
        ), new RagProperties(), null);

        RagEvalReport report = runner.evaluate(evalFile, 5, 0.0);

        assertEquals(1, report.totalCases());
        assertEquals(1.0, report.recallAt3(), 0.0001);
        assertEquals(0.5, report.mrrAt5(), 0.0001);
        assertTrue(report.cases().get(0).retrieved().get(1).relevant());
    }
}
