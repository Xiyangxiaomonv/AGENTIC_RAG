package com.example.rag.chat.agent.eval;

import com.example.rag.chat.agent.AgentChatService;
import com.example.rag.chat.agent.AgentWorkflowRun;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class AgentEvalRunner implements ApplicationRunner {

    private final AgentChatService agentChatService;
    private final ApplicationContext applicationContext;
    private final ObjectMapper objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public AgentEvalRunner(AgentChatService agentChatService, ApplicationContext applicationContext) {
        this.agentChatService = agentChatService;
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!"agent-eval".equalsIgnoreCase(readOption(args, "app.mode", ""))) {
            return;
        }

        Path evalFile = Path.of(readOption(args, "agent.eval.file", "eval/agent-workflow-eval.jsonl"));
        Path reportFile = Path.of(readOption(args, "agent.eval.report", "target/agent-eval-report.json"));
        AgentEvalReport report = evaluate(evalFile);
        Path reportParent = reportFile.toAbsolutePath().getParent();
        if (reportParent != null) {
            Files.createDirectories(reportParent);
        }
        objectMapper.writeValue(reportFile.toFile(), report);
        System.out.printf("Agent eval completed: cases=%d passRate=%.3f report=%s%n",
                report.totalCases(), report.passRate(), reportFile.toAbsolutePath());
        SpringApplication.exit(applicationContext, () -> 0);
    }

    public AgentEvalReport evaluate(Path evalFile) throws IOException {
        List<AgentEvalCase> cases = loadCases(evalFile);
        List<AgentEvalCaseResult> results = new ArrayList<>();

        for (AgentEvalCase evalCase : cases) {
            AgentWorkflowRun run = agentChatService.runWorkflow("demo-user-1", "agent-eval-session", evalCase.query());
            List<String> actualTools = run.executions().stream()
                    .map(execution -> execution.toolName())
                    .toList();
            List<String> errors = compare(evalCase, run, actualTools);
            results.add(new AgentEvalCaseResult(
                    evalCase.id(),
                    evalCase.query(),
                    errors.isEmpty(),
                    run.decision().intent().name(),
                    run.decision().workflowType().name(),
                    run.decision().riskLevel().name(),
                    run.decision().humanHandoff(),
                    actualTools,
                    errors));
        }

        int total = Math.max(results.size(), 1);
        double passRate = results.stream().filter(AgentEvalCaseResult::passed).count() / (double) total;
        return new AgentEvalReport(Instant.now().toString(), evalFile.toString(), cases.size(), passRate, results);
    }

    private List<String> compare(AgentEvalCase evalCase, AgentWorkflowRun run, List<String> actualTools) {
        List<String> errors = new ArrayList<>();
        if (!Objects.equals(evalCase.expectedIntent(), run.decision().intent().name())) {
            errors.add("intent expected " + evalCase.expectedIntent() + " but was " + run.decision().intent());
        }
        if (!Objects.equals(evalCase.expectedWorkflowType(), run.decision().workflowType().name())) {
            errors.add("workflow expected " + evalCase.expectedWorkflowType() + " but was " + run.decision().workflowType());
        }
        if (!Objects.equals(evalCase.expectedRiskLevel(), run.decision().riskLevel().name())) {
            errors.add("risk expected " + evalCase.expectedRiskLevel() + " but was " + run.decision().riskLevel());
        }
        if (evalCase.expectedHumanHandoff() != run.decision().humanHandoff()) {
            errors.add("humanHandoff expected " + evalCase.expectedHumanHandoff() + " but was " + run.decision().humanHandoff());
        }
        for (String expectedTool : evalCase.expectedTools()) {
            if (!actualTools.contains(expectedTool)) {
                errors.add("missing expected tool " + expectedTool);
            }
        }
        return errors;
    }

    private List<AgentEvalCase> loadCases(Path evalFile) throws IOException {
        List<AgentEvalCase> cases = new ArrayList<>();
        for (String line : Files.readAllLines(evalFile, StandardCharsets.UTF_8)) {
            if (line == null || line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            cases.add(objectMapper.readValue(line, AgentEvalCase.class));
        }
        return cases;
    }

    private static String readOption(ApplicationArguments args, String name, String defaultValue) {
        List<String> values = args.getOptionValues(name);
        if (values == null || values.isEmpty()) {
            return defaultValue;
        }
        return values.get(0);
    }
}
