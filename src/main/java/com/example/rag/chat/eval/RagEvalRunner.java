package com.example.rag.chat.eval;

import com.example.rag.chat.config.RagProperties;
import com.example.rag.chat.rag.RagRetriever;
import com.example.rag.chat.rag.RetrievedSnippet;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class RagEvalRunner implements ApplicationRunner {

    private final RagRetriever ragRetriever;
    private final RagProperties ragProperties;
    private final ApplicationContext applicationContext;
    private final ObjectMapper objectMapper;

    public RagEvalRunner(RagRetriever ragRetriever,
                         RagProperties ragProperties,
                         ApplicationContext applicationContext) {
        this.ragRetriever = ragRetriever;
        this.ragProperties = ragProperties;
        this.applicationContext = applicationContext;
        this.objectMapper = new ObjectMapper()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!"eval".equalsIgnoreCase(readOption(args, "app.mode", ""))) {
            return;
        }

        Path evalFile = Path.of(readOption(args, "eval.file", "eval/ecommerce-rag-eval.jsonl"));
        Path reportFile = Path.of(readOption(args, "eval.report", "target/eval-report.json"));
        int topK = Integer.parseInt(readOption(args, "eval.top-k", "5"));
        double minScore = Double.parseDouble(readOption(args, "eval.min-score", String.valueOf(ragProperties.getMinScore())));

        RagEvalReport report = evaluate(evalFile, topK, minScore);
        Path reportParent = reportFile.toAbsolutePath().getParent();
        if (reportParent != null) {
            Files.createDirectories(reportParent);
        }
        objectMapper.writeValue(reportFile.toFile(), report);

        System.out.printf("RAG eval completed: cases=%d recall@3=%.3f recall@5=%.3f mrr@5=%.3f report=%s%n",
                report.totalCases(),
                report.recallAt3(),
                report.recallAt5(),
                report.mrrAt5(),
                reportFile.toAbsolutePath());
        SpringApplication.exit(applicationContext, () -> 0);
    }

    public RagEvalReport evaluate(Path evalFile, int topK, double minScore) throws IOException {
        List<RagEvalCase> cases = loadCases(evalFile);
        List<RagEvalCaseResult> results = new ArrayList<>();

        for (RagEvalCase evalCase : cases) {
            List<RetrievedSnippet> snippets = ragRetriever.retrieve(evalCase.query(), topK, minScore);
            List<RagEvalRetrievedItem> retrieved = new ArrayList<>();
            int firstRelevantRank = 0;

            for (int index = 0; index < snippets.size(); index++) {
                RetrievedSnippet snippet = snippets.get(index);
                int rank = index + 1;
                boolean relevant = isRelevant(evalCase, snippet);
                if (relevant && firstRelevantRank == 0) {
                    firstRelevantRank = rank;
                }
                retrieved.add(new RagEvalRetrievedItem(
                        rank,
                        snippet.source(),
                        shorten(snippet.content(), 240),
                        snippet.score(),
                        relevant));
            }

            boolean hitAt3 = firstRelevantRank > 0 && firstRelevantRank <= 3;
            boolean hitAt5 = firstRelevantRank > 0 && firstRelevantRank <= 5;
            double reciprocalRank = hitAt5 ? 1.0 / firstRelevantRank : 0.0;
            results.add(new RagEvalCaseResult(
                    evalCase.id(),
                    evalCase.query(),
                    hitAt3,
                    hitAt5,
                    firstRelevantRank,
                    reciprocalRank,
                    retrieved));
        }

        int total = Math.max(results.size(), 1);
        double recallAt3 = results.stream().filter(RagEvalCaseResult::hitAt3).count() / (double) total;
        double recallAt5 = results.stream().filter(RagEvalCaseResult::hitAt5).count() / (double) total;
        double mrrAt5 = results.stream().mapToDouble(RagEvalCaseResult::reciprocalRank).sum() / total;

        Map<String, Object> config = new HashMap<>();
        config.put("topK", topK);
        config.put("minScore", minScore);
        config.put("ragTopK", ragProperties.getTopK());
        config.put("ragMinScore", ragProperties.getMinScore());
        config.put("rerankEnabled", ragProperties.isRerankEnabled());
        config.put("rerankProvider", ragProperties.getRerankProvider());

        return new RagEvalReport(
                Instant.now().toString(),
                evalFile.toString(),
                cases.size(),
                recallAt3,
                recallAt5,
                mrrAt5,
                config,
                results);
    }

    private List<RagEvalCase> loadCases(Path evalFile) throws IOException {
        List<RagEvalCase> cases = new ArrayList<>();
        for (String line : Files.readAllLines(evalFile, StandardCharsets.UTF_8)) {
            if (line == null || line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            cases.add(objectMapper.readValue(line, RagEvalCase.class));
        }
        return cases;
    }

    private static boolean isRelevant(RagEvalCase evalCase, RetrievedSnippet snippet) {
        String source = Objects.toString(snippet.source(), "");
        String content = Objects.toString(snippet.content(), "");

        if (evalCase.expectedSources() != null) {
            for (String expectedSource : evalCase.expectedSources()) {
                if (expectedSource != null && !expectedSource.isBlank() && source.contains(expectedSource)) {
                    return true;
                }
            }
        }

        if (evalCase.expectedProductIds() != null) {
            for (Long productId : evalCase.expectedProductIds()) {
                if (productId != null && source.contains("commerce/product/" + productId + "/")) {
                    return true;
                }
            }
        }

        if (evalCase.mustMention() != null && !evalCase.mustMention().isEmpty()) {
            return evalCase.mustMention().stream()
                    .filter(Objects::nonNull)
                    .filter(term -> !term.isBlank())
                    .allMatch(content::contains);
        }

        return false;
    }

    private static String readOption(ApplicationArguments args, String name, String defaultValue) {
        List<String> values = args.getOptionValues(name);
        if (values == null || values.isEmpty()) {
            return defaultValue;
        }
        return values.get(0);
    }

    private static String shorten(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen) + "...";
    }
}
