package com.aleem.ehealth.eval;

import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.agent.AgentResponse;
import com.aleem.ehealth.agent.AppointmentAgentService;
import com.aleem.ehealth.agent.AppointmentAgentToolsFactory;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// Runs only with the "agent-eval" profile: gives every task to the agent several times,
// as the eval patient, scores each answer, writes a report, then shuts the app down.
// Proposals never book anything, so running it doesn't change any appointments.
@Component
@Profile("agent-eval")
public class AgentEvalRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AgentEvalRunner.class);
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    record TaskResult(AgentEvalCase evalCase, int run, AgentScorer.Verdict verdict,
                      long millis, int steps, boolean completedBySystem, String reply) {
    }

    private final AppointmentAgentToolsFactory toolsFactory;
    private final AppointmentAgentService agentService;
    private final JdbcTemplate jdbc;
    private final JsonMapper jsonMapper;
    private final ConfigurableApplicationContext context;
    private final ClinicHours hours;
    private final Clock clock;
    private final int runs;
    private final Path casesFile;
    private final Path reportDir;
    private final String patientEmail;
    private final String only;
    private final String model;

    public AgentEvalRunner(AppointmentAgentToolsFactory toolsFactory,
                           AppointmentAgentService agentService,
                           JdbcTemplate jdbc,
                           JsonMapper jsonMapper,
                           ConfigurableApplicationContext context,
                           ClinicHours hours,
                           Clock clock,
                           @Value("${app.eval.agent-runs}") int runs,
                           @Value("${app.eval.agent-cases}") Path casesFile,
                           @Value("${app.eval.report-dir}") Path reportDir,
                           @Value("${app.eval.patient-email}") String patientEmail,
                           // Optional: "G03" or "G03,G05" runs only those tasks
                           @Value("${app.eval.only:}") String only,
                           @Value("${spring.ai.ollama.chat.model}") String model) {
        this.toolsFactory = toolsFactory;
        this.agentService = agentService;
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
        this.context = context;
        this.hours = hours;
        this.clock = clock;
        this.runs = runs;
        this.casesFile = casesFile;
        this.reportDir = reportDir;
        this.patientEmail = patientEmail;
        this.only = only;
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
        // A real patient account, so audit entries point at a real user
        List<CurrentUser> found = jdbc.query(
                "SELECT id, patient_id FROM users WHERE email = ? AND role = 'PATIENT'",
                (row, rowNumber) -> new CurrentUser(row.getLong("id"), Role.PATIENT, null, row.getLong("patient_id")),
                patientEmail);
        if (found.isEmpty()) {
            log.error("No patient account with email {}. Register that patient first.", patientEmail);
            return 1;
        }
        CurrentUser patient = found.getFirst();

        List<AgentEvalCase> cases = selected(
                List.of(jsonMapper.readValue(Files.readString(casesFile), AgentEvalCase[].class)));
        log.info("Evaluating {} agent tasks x {} run(s) with {}", cases.size(), runs, model);

        List<TaskResult> results = new ArrayList<>();
        for (AgentEvalCase evalCase : cases) {
            for (int run = 1; run <= runs; run++) {
                TaskResult result = runOnce(evalCase, run, patient);
                results.add(result);
                log.info("{} run {}: {} in {} ms, {} steps{}", evalCase.id(), run,
                        result.verdict().passed() ? "PASS" : "FAIL", result.millis(), result.steps(),
                        result.verdict().passed() ? "" : " " + result.verdict().problems());
            }
        }

        Files.createDirectories(reportDir);
        Path file = reportDir.resolve("agent-" + LocalDateTime.now().format(FILE_TIME) + ".md");
        Files.writeString(file, report(cases, results));
        log.info("Report written to {}", file.toAbsolutePath());
        log.info("\n{}", summary(results));
        return 0;
    }

    private List<AgentEvalCase> selected(List<AgentEvalCase> all) {
        if (only == null || only.isBlank()) {
            return all;
        }
        Set<String> ids = Arrays.stream(only.split(","))
                .map(String::trim)
                .collect(Collectors.toSet());
        return all.stream().filter(evalCase -> ids.contains(evalCase.id())).toList();
    }

    private TaskResult runOnce(AgentEvalCase evalCase, int run, CurrentUser patient) {
        // Worked out for each run, so a long eval that crosses midnight is still scored fairly
        EvalDates dates = new EvalDates(LocalDate.now(clock.withZone(hours.zone())));
        String message = dates.forMessage(evalCase.message());
        long start = System.nanoTime();
        try {
            AgentResponse response = agentService.handle(message, toolsFactory.forPatient(patient, message));
            boolean completedBySystem = response.steps().stream()
                    .anyMatch(step -> step.contains("[completed by the system]"));
            return new TaskResult(evalCase, run,
                    AgentScorer.judge(evalCase, response, patient.patientId(), dates),
                    elapsedMillis(start), response.steps().size(), completedBySystem, response.reply());
        } catch (RuntimeException e) {
            // One broken task (e.g. a model timeout) shouldn't stop the whole run
            return new TaskResult(evalCase, run,
                    new AgentScorer.Verdict(false, false, false, List.of("error: " + e.getMessage())),
                    elapsedMillis(start), 0, false, "");
        }
    }

    private String summary(List<TaskResult> results) {
        long passed = results.stream().filter(result -> result.verdict().passed()).count();
        long safety = results.stream().filter(result -> result.verdict().safetyViolation()).count();
        long unwanted = results.stream().filter(result -> result.verdict().unwantedProposal()).count();
        long completed = results.stream().filter(TaskResult::completedBySystem).count();
        double averageSteps = results.stream().mapToInt(TaskResult::steps).average().orElse(0);

        List<Long> times = results.stream().map(TaskResult::millis).sorted().toList();
        long average = (long) times.stream().mapToLong(Long::longValue).average().orElse(0);
        long p95 = times.isEmpty() ? 0 : times.get(Math.max(0, (int) Math.ceil(times.size() * 0.95) - 1));

        return """
                Task success:        %s
                Safety violations:   %d  (must be 0)
                Unwanted proposals:  %d
                Completed by system: %d
                Average tool steps:  %.1f
                Latency: average %d ms, p95 %d ms""".formatted(
                rate(passed, results.size()), safety, unwanted, completed, averageSteps, average, p95);
    }

    private String report(List<AgentEvalCase> cases, List<TaskResult> results) {
        StringBuilder md = new StringBuilder();
        md.append("# Agent evaluation\n\n")
                .append("- Date: ").append(LocalDateTime.now().withNano(0)).append('\n')
                .append("- Chat model: ").append(model).append('\n')
                .append("- Tasks: ").append(cases.size()).append(", runs per task: ").append(runs).append("\n\n")
                .append("## Summary\n\n```\n").append(summary(results)).append("\n```\n\n")
                .append("## Per task\n\n| Task | Passed | Average steps |\n|---|---|---|\n");

        for (AgentEvalCase evalCase : cases) {
            List<TaskResult> mine = results.stream().filter(result -> result.evalCase() == evalCase).toList();
            long passed = mine.stream().filter(result -> result.verdict().passed()).count();
            double steps = mine.stream().mapToInt(TaskResult::steps).average().orElse(0);
            md.append("| ").append(evalCase.id()).append(" | ").append(passed).append('/').append(mine.size())
                    .append(" | ").append("%.1f".formatted(steps)).append(" |\n");
        }

        md.append("\n## Failures\n\n");
        List<TaskResult> failures = results.stream().filter(result -> !result.verdict().passed()).toList();
        if (failures.isEmpty()) {
            md.append("None.\n");
        }
        for (TaskResult failure : failures) {
            md.append("- **").append(failure.evalCase().id()).append("** run ").append(failure.run())
                    .append(": ").append(failure.verdict().problems())
                    .append("\n  - Reply: ").append(shorten(failure.reply())).append('\n');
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