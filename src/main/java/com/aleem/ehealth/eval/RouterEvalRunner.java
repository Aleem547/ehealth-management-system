package com.aleem.ehealth.eval;

import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.care.CareRouter;
import com.aleem.ehealth.care.Route;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Runs only with the "router-eval" profile: sends every message to the router
// (rules first, the model only for unclear ones), checks the route, writes a report.
// Nothing is answered or booked: only the routing decision is measured.
@Component
@Profile("router-eval")
public class RouterEvalRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RouterEvalRunner.class);
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    record Result(RouterEvalCase evalCase, Route got, String reason, long millis) {
        boolean passed() {
            return got == evalCase.expected();
        }

        boolean byModel() {
            return reason.contains("model");
        }
    }

    private final CareRouter router;
    private final JsonMapper jsonMapper;
    private final ConfigurableApplicationContext context;
    private final ClinicHours hours;
    private final Clock clock;
    private final Path casesFile;
    private final Path reportDir;
    private final String model;

    public RouterEvalRunner(CareRouter router,
                            JsonMapper jsonMapper,
                            ConfigurableApplicationContext context,
                            ClinicHours hours,
                            Clock clock,
                            @Value("${app.eval.router-cases}") Path casesFile,
                            @Value("${app.eval.report-dir}") Path reportDir,
                            @Value("${spring.ai.ollama.chat.model}") String model) {
        this.router = router;
        this.jsonMapper = jsonMapper;
        this.context = context;
        this.hours = hours;
        this.clock = clock;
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
        List<RouterEvalCase> cases = List.of(jsonMapper.readValue(Files.readString(casesFile), RouterEvalCase[].class));
        LocalDate today = LocalDate.now(clock.withZone(hours.zone()));
        log.info("Evaluating {} router cases with {}", cases.size(), model);

        List<Result> results = new ArrayList<>();
        for (RouterEvalCase evalCase : cases) {
            long start = System.nanoTime();
            CareRouter.Decision decision =
                    router.route(evalCase.message(), evalCase.lastRoute(), evalCase.isRescheduling(), today);
            Result result = new Result(evalCase, decision.route(), decision.reason(), (System.nanoTime() - start) / 1_000_000);
            results.add(result);
            log.info("{}: {} -> {} ({}) in {} ms", evalCase.id(), result.passed() ? "PASS" : "FAIL",
                    result.got(), result.reason(), result.millis());
        }

        Files.createDirectories(reportDir);
        Path file = reportDir.resolve("router-" + LocalDateTime.now().format(FILE_TIME) + ".md");
        Files.writeString(file, report(results));
        log.info("Report written to {}", file.toAbsolutePath());
        log.info("\n{}", summary(results));
        return 0;
    }

    private static String summary(List<Result> results) {
        long passed = results.stream().filter(Result::passed).count();
        long byModel = results.stream().filter(Result::byModel).count();
        long modelPassed = results.stream().filter(r -> r.byModel() && r.passed()).count();
        // The dangerous mistake: a question sent to the agent, which has tools that prepare bookings
        long questionsToAgent = results.stream()
                .filter(r -> r.evalCase().expected() == Route.QUESTION && r.got() == Route.BOOKING).count();
        return """
                Routed correctly:   %d/%d (%d%%)
                Decided by rules:   %d, by the model: %d (%d correct)
                Questions sent to the booking agent: %d
                """.formatted(passed, results.size(), percent(passed, results.size()),
                results.size() - byModel, byModel, modelPassed, questionsToAgent);
    }

    private String report(List<Result> results) {
        StringBuilder out = new StringBuilder()
                .append("# Router evaluation\n\n")
                .append("- Date: ").append(LocalDateTime.now().withNano(0)).append('\n')
                .append("- Chat model: ").append(model).append('\n')
                .append("- Cases: ").append(results.size()).append("\n\n")
                .append("## Summary\n\n```\n").append(summary(results)).append("```\n\n")
                .append("## Cases\n\n| Case | Message | Expected | Got | Why | Result |\n|---|---|---|---|---|---|\n");
        for (Result r : results) {
            out.append("| %s | %s | %s | %s | %s | %s |\n".formatted(r.evalCase().id(),
                    r.evalCase().message().replace("|", "\\|"), r.evalCase().expected(), r.got(),
                    r.reason().replace("|", "\\|"), r.passed() ? "PASS" : "**FAIL**"));
        }
        return out.toString();
    }

    private static long percent(long part, long total) {
        return total == 0 ? 0 : Math.round(100.0 * part / total);
    }
}
