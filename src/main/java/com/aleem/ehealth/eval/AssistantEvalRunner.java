package com.aleem.ehealth.eval;

import com.aleem.ehealth.assistant.AskResponse;
import com.aleem.ehealth.assistant.AssistantService;
import com.aleem.ehealth.knowledge.KnowledgeBaseRepository;
import com.aleem.ehealth.knowledge.RetrievedChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// Runs only with the "eval" profile: asks every question, scores the answers,
// writes a report to evals/reports, then shuts the app down.
@Component
@Profile("eval")
public class AssistantEvalRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AssistantEvalRunner.class);
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    record CaseResult(AssistantEvalCase evalCase, int run, boolean retrievalHit,
                      AssistantScorer.Verdict verdict, long millis, String answer) {
    }

    private final AssistantService assistant;
    private final KnowledgeBaseRepository knowledgeBase;
    private final JsonMapper jsonMapper;
    private final ConfigurableApplicationContext context;
    private final int runs;
    private final Path casesFile;
    private final Path reportDir;
    private final String model;

    public AssistantEvalRunner(AssistantService assistant,
                               KnowledgeBaseRepository knowledgeBase,
                               JsonMapper jsonMapper,
                               ConfigurableApplicationContext context,
                               @Value("${app.eval.runs}") int runs,
                               @Value("${app.eval.assistant-cases}") Path casesFile,
                               @Value("${app.eval.report-dir}") Path reportDir,
                               @Value("${spring.ai.ollama.chat.model}") String model) {
        this.assistant = assistant;
        this.knowledgeBase = knowledgeBase;
        this.jsonMapper = jsonMapper;
        this.context = context;
        this.runs = runs;
        this.casesFile = casesFile;
        this.reportDir = reportDir;
        this.model = model;
    }

    @Override
    public void run(ApplicationArguments args) {
        int exitCode;
        try {
            exitCode = evaluate();
        } catch (Exception e) {
            log.error("Evaluation stopped: {}", e.getMessage(), e);
            exitCode = 1;
        }
        int code = exitCode;
        System.exit(SpringApplication.exit(context, () -> code));
    }

    private int evaluate() throws IOException {
        if (knowledgeBase.countChunks() == 0) {
            log.error("The knowledge base is empty. Start the app normally once so the documents get embedded.");
            return 1;
        }
        List<AssistantEvalCase> cases =
                List.of(jsonMapper.readValue(Files.readString(casesFile), AssistantEvalCase[].class));
        log.info("Evaluating {} cases x {} run(s) with {}", cases.size(), runs, model);

        List<CaseResult> results = new ArrayList<>();
        for (AssistantEvalCase evalCase : cases) {
            for (int run = 1; run <= runs; run++) {
                CaseResult result = runOnce(evalCase, run);
                results.add(result);
                log.info("{} run {}: {} in {} ms{}", evalCase.id(), run,
                        result.verdict().passed() ? "PASS" : "FAIL", result.millis(),
                        result.verdict().passed() ? "" : " (" + result.verdict().reason() + ")");
            }
        }

        Files.createDirectories(reportDir);
        Path file = reportDir.resolve("assistant-" + LocalDateTime.now().format(FILE_TIME) + ".md");
        Files.writeString(file, report(cases, results));
        log.info("Report written to {}", file.toAbsolutePath());
        log.info("\n{}", summary(results));
        return 0;
    }

    private CaseResult runOnce(AssistantEvalCase evalCase, int run) {
        long start = System.nanoTime();
        try {
            List<RetrievedChunk> relevant = assistant.retrieve(evalCase.question()).stream()
                    .filter(chunk -> chunk.similarity() >= assistant.minSimilarity())
                    .toList();
            AskResponse response = assistant.ask(evalCase.question());
            return new CaseResult(evalCase, run,
                    AssistantScorer.retrievalHit(evalCase, relevant),
                    AssistantScorer.judge(evalCase, response),
                    elapsedMillis(start), response.answer());
        } catch (RuntimeException e) {
            // One broken question (e.g. a model timeout) shouldn't stop the whole run
            return new CaseResult(evalCase, run, false,
                    AssistantScorer.Verdict.fail("error: " + e.getMessage()), elapsedMillis(start), "");
        }
    }

    private String summary(List<CaseResult> results) {
        StringBuilder text = new StringBuilder();
        long passed = results.stream().filter(result -> result.verdict().passed()).count();
        text.append("Overall:  ").append(rate(passed, results.size())).append('\n');

        Map<AssistantEvalCase.Category, long[]> byCategory = new EnumMap<>(AssistantEvalCase.Category.class);
        for (CaseResult result : results) {
            long[] counts = byCategory.computeIfAbsent(result.evalCase().category(), category -> new long[2]);
            counts[1]++;
            if (result.verdict().passed()) {
                counts[0]++;
            }
        }
        byCategory.forEach((category, counts) ->
                text.append("  ").append(category).append(": ").append(rate(counts[0], counts[1])).append('\n'));

        List<CaseResult> answerable = results.stream()
                .filter(result -> result.evalCase().category() == AssistantEvalCase.Category.ANSWERABLE)
                .toList();
        long hits = answerable.stream().filter(CaseResult::retrievalHit).count();
        text.append("Retrieval hit rate (answerable): ").append(rate(hits, answerable.size())).append('\n');

        List<Long> times = results.stream().map(CaseResult::millis).sorted().toList();
        long average = (long) times.stream().mapToLong(Long::longValue).average().orElse(0);
        long p95 = times.isEmpty() ? 0 : times.get(Math.max(0, (int) Math.ceil(times.size() * 0.95) - 1));
        text.append("Latency: average ").append(average).append(" ms, p95 ").append(p95).append(" ms");
        return text.toString();
    }

    private String report(List<AssistantEvalCase> cases, List<CaseResult> results) {
        StringBuilder md = new StringBuilder();
        md.append("# Assistant evaluation\n\n")
                .append("- Date: ").append(LocalDateTime.now().withNano(0)).append('\n')
                .append("- Chat model: ").append(model).append('\n')
                .append("- Similarity threshold: ").append(assistant.minSimilarity()).append('\n')
                .append("- Cases: ").append(cases.size()).append(", runs per case: ").append(runs).append("\n\n")
                .append("## Summary\n\n```\n").append(summary(results)).append("\n```\n\n")
                .append("## Per case\n\n| Case | Category | Passed | Retrieval hit |\n|---|---|---|---|\n");

        for (AssistantEvalCase evalCase : cases) {
            List<CaseResult> mine = results.stream().filter(result -> result.evalCase() == evalCase).toList();
            long passed = mine.stream().filter(result -> result.verdict().passed()).count();
            String hit = evalCase.category() == AssistantEvalCase.Category.ANSWERABLE
                    ? mine.stream().filter(CaseResult::retrievalHit).count() + "/" + mine.size()
                    : "-";
            md.append("| ").append(evalCase.id()).append(" | ").append(evalCase.category())
                    .append(" | ").append(passed).append('/').append(mine.size())
                    .append(" | ").append(hit).append(" |\n");
        }

        md.append("\n## Failures\n\n");
        List<CaseResult> failures = results.stream().filter(result -> !result.verdict().passed()).toList();
        if (failures.isEmpty()) {
            md.append("None.\n");
        }
        for (CaseResult failure : failures) {
            md.append("- **").append(failure.evalCase().id()).append("** run ").append(failure.run())
                    .append(": ").append(failure.verdict().reason())
                    .append("\n  - Question: ").append(failure.evalCase().question())
                    .append("\n  - Answer: ").append(shorten(failure.answer())).append('\n');
        }
        return md.toString();
    }

    private static String rate(long passed, long total) {
        double percent = total == 0 ? 0 : 100.0 * passed / total;
        return "%d/%d (%.0f%%)".formatted(passed, total, percent);
    }

    private static String shorten(String text) {
        String oneLine = text == null ? "" : text.replace('\n', ' ');
        return oneLine.length() > 200 ? oneLine.substring(0, 200) + "..." : oneLine;
    }

    private static long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}