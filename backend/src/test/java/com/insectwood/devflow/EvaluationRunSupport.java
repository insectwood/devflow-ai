package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.insectwood.devflow.agent.Agent;
import com.insectwood.devflow.agent.AgentException;
import com.insectwood.devflow.agent.AgentOrchestrator;
import com.insectwood.devflow.agent.Sleeper;
import com.insectwood.devflow.agent.analysis.AnalysisPromptVariants;
import com.insectwood.devflow.eval.EvaluationMetrics;
import com.insectwood.devflow.eval.JudgingFiles;
import com.insectwood.devflow.eval.ResultFolder;
import com.insectwood.devflow.eval.RunRecord;
import com.insectwood.devflow.llm.LlmClient;
import com.insectwood.devflow.llm.LlmException;
import com.insectwood.devflow.llm.LlmProperties;
import com.insectwood.devflow.llm.LlmRequest;
import com.insectwood.devflow.llm.LlmResponse;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;

/**
 * The repeated evaluation (design S8 sections 2 to 5): A1, B1, A2, B2 and so on, each agent run on a new
 * project. A is the analysis with prompt v0.1; B is the application's analysis, the adoption of every
 * candidate, the three approvals and the design generation. Each run is saved as soon as it ends.
 */
@Import(EvaluationRunSupport.Recording.class)
abstract class EvaluationRunSupport extends ApiTestSupport {

    protected static final int CALL_LIMIT = 25;
    /** What one agent run can use: the first call and two retries. */
    private static final int CALLS_PER_RUN = 3;
    private static final int PAIRS = 5;
    /** Between two agent runs, so that the rate limit of the API is not what is measured. */
    protected static final Duration PAUSE = Duration.ofSeconds(20);

    @Autowired
    protected RecordingLlm recording;

    @Autowired
    private AgentOrchestrator orchestrator;

    @Autowired
    private LlmProperties llmProperties;

    @Autowired
    private BeanFactory beans;

    @Autowired
    private Sleeper sleeper;

    private Session pm;
    private Session pmo;
    private Session customer;
    private JsonNode samples;
    private ResultFolder folder;
    private String stopped;
    private List<String> notStarted;
    private int startedRuns;

    /** @param stoppedBecause null when every planned run was started or the call limit ended it */
    record Outcome(ResultFolder folder, String stoppedBecause, int calls) {
    }

    protected Outcome evaluate(Path results, Path sampleFolder) throws Exception {
        // Before anything else: an existing result stops here, without a call
        folder = ResultFolder.create(results, LocalDate.now(ZoneId.of("Asia/Tokyo")), llmProperties.apiKey(),
                sleeper);
        stopped = null;
        startedRuns = 0;
        notStarted = new ArrayList<>();
        folder.meta(new ResultFolder.Meta(Instant.now().toString(), recording.model(), llmProperties.effort(),
                llmProperties.maxTokens(), llmProperties.callTimeout().toString(),
                llmProperties.runTimeout().toString(), PAUSE.toSeconds(), CALL_LIMIT, EvaluationMetrics.INPUT_PRICE,
                EvaluationMetrics.OUTPUT_PRICE, false, 0, false, null, List.of(), ResultFolder.COMPARISON));
        recording.start(() -> folder.meta(folder.meta().with(true, recording.calls(), false, null, notStarted)));
        samples = objectMapper.readTree(Files.readString(
                sampleFolder.resolve("order-management-requirements.json"), StandardCharsets.UTF_8))
                .get("requirements");
        pm = newSession();
        pmo = newSession();
        customer = newSession();

        Agent<?, ?> earlier = AnalysisPromptVariants.v01(beans);
        for (int i = 1; i <= PAIRS && stopped == null; i++) {
            runA("A" + i, earlier);
            if (stopped == null) {
                runB("B" + i);
            }
        }

        folder.meta(folder.meta().with(recording.answered(), recording.calls(), true, stopped, notStarted));
        JudgingFiles.generate(folder, sampleFolder, new SecureRandom());
        return new Outcome(folder, stopped, recording.calls());
    }

    private void runA(String label, Agent<?, ?> earlier) throws Exception {
        if (!canStart(label)) {
            return;
        }
        String project = projectWithRequirements();
        beginRun();
        long start = System.nanoTime();
        String runId = null;
        try {
            runId = orchestrator.run(earlier, UUID.fromString(project), UUID.fromString(pm.userId()))
                    .runId().toString();
        } catch (AgentException e) {
            // A failed run is a result of the evaluation
        } finally {
            // Also saved when something unexpected goes through: the answer was paid for
            saveAnalysis(label, project, runId, millisSince(start));
        }
    }

    private void runB(String label) throws Exception {
        if (!canStart(label + "-analysis")) {
            notStarted.add(label + "-design: the analysis was not started");
            return;
        }
        String project = projectWithRequirements();
        assertThat(addRole(pm, project, pmo, "PMO").statusCode()).isEqualTo(201);
        assertThat(addRole(pm, project, customer, "CUSTOMER").statusCode()).isEqualTo(201);

        beginRun();
        long start = System.nanoTime();
        HttpResponse<String> response = call(pm, "POST", "/api/projects/" + project + "/analysis-runs", null);
        String runId = response.statusCode() == 201 ? body(response).get("run_id").asString() : null;
        saveAnalysis(label, project, runId, millisSince(start));
        requireExpected(response, label + "-analysis");
        if (runId == null) {
            notStarted.add(label + "-design: the analysis failed");
            return;
        }
        if (stopped != null || !approveRequirements(project, runId)) {
            notStarted.add(label + "-design: " + (stopped != null ? "stopped" : "adoption or approval failed"));
            return;
        }
        if (!canStart(label + "-design")) {
            return;
        }
        beginRun();
        start = System.nanoTime();
        response = call(pm, "POST", "/api/projects/" + project + "/design-runs", null);
        saveDesign(label, project,
                response.statusCode() == 201 ? body(response).get("id").asString() : null, millisSince(start));
        requireExpected(response, label + "-design");
    }

    /** Before the clock of a run starts, so that the pause is not part of its time. */
    private void beginRun() {
        if (startedRuns++ > 0) {
            sleeper.sleep(PAUSE);
        }
        recording.beginRun();
    }

    /**
     * 201 is success; 502 and a discarded run (409 RUN_DISCARDED) are failed agent runs. Anything else,
     * another 409 too, is a fault of the program.
     */
    static boolean isRunResult(int status, String code) {
        return status == 201 || status == 502 || status == 409 && "RUN_DISCARDED".equals(code);
    }

    private void requireExpected(HttpResponse<String> response, String run) {
        String code = response.statusCode() == 409 ? body(response).get("code").asString() : null;
        if (!isRunResult(response.statusCode(), code)) {
            throw new IllegalStateException(run + ": unexpected HTTP " + response.statusCode() + ". "
                    + ResultFolder.advice(recording.answered()));
        }
    }

    private boolean canStart(String run) {
        if (CALL_LIMIT - recording.calls() >= CALLS_PER_RUN) {
            return true;
        }
        notStarted.add(run + ": calls left " + (CALL_LIMIT - recording.calls()));
        return false;
    }

    private String projectWithRequirements() throws Exception {
        String project = newProject(pm);
        for (JsonNode sample : samples) {
            assertThat(call(pm, "POST", requirementsPath(project), sample.toString()).statusCode()).isEqualTo(201);
        }
        return project;
    }

    private boolean approveRequirements(String project, String runId) throws Exception {
        JsonNode analysis = body(get(pm, "/api/analysis-runs/" + runId));
        var request = objectMapper.createObjectNode();
        var selections = request.putArray("selections");
        analysis.get("candidates").valueStream()
                .map(c -> c.get("requirement_id").asString())
                .distinct()
                .forEach(requirementId -> {
                    var ids = selections.addObject().put("requirement_id", requirementId).putArray("candidate_ids");
                    analysis.get("candidates").valueStream()
                            .filter(c -> c.get("requirement_id").asString().equals(requirementId))
                            .forEach(c -> ids.add(c.get("id").asString()));
                });
        if (call(pm, "POST", "/api/analysis-runs/" + runId + "/adoptions", request.toString()).statusCode() != 200) {
            return false;
        }
        String deliverable = body(get(pm, "/api/projects/" + project + "/deliverables")).valueStream()
                .filter(d -> d.get("type").asString().equals("REQUIREMENTS"))
                .findFirst()
                .orElseThrow()
                .get("id")
                .asString();
        if (!decide(pm, deliverable, "submit")) {
            return false;
        }
        for (Session approver : List.of(pm, pmo, customer)) {
            if (!decide(approver, deliverable, "approve")) {
                return false;
            }
        }
        return true;
    }

    private boolean decide(Session session, String deliverable, String operation) throws Exception {
        String path = "/api/deliverables/" + deliverable;
        var request = objectMapper.createObjectNode()
                .put("row_version", body(get(pm, path)).get("row_version").asLong());
        return call(session, "POST", path + "/" + operation, request.toString()).statusCode() == 200;
    }

    private void saveAnalysis(String label, String project, String runId, long millis) throws Exception {
        List<RunRecord.Finding> findings = new ArrayList<>();
        List<RunRecord.Candidate> candidates = new ArrayList<>();
        List<String> perspectives = new ArrayList<>();
        if (runId != null) {
            JsonNode analysis = body(get(pm, "/api/analysis-runs/" + runId));
            analysis.get("findings").forEach(f -> findings.add(new RunRecord.Finding(f.get("kind").asString(),
                    f.get("severity").asString(), f.get("description").asString(),
                    strings(f.get("requirement_codes")))));
            analysis.get("candidates").forEach(c -> candidates.add(new RunRecord.Candidate(
                    c.get("requirement_code").asString(), c.get("text").asString())));
            perspectives.addAll(strings(analysis.get("checked_perspectives")));
        }
        save(label, RunRecord.Step.ANALYSIS, project, millis, findings, candidates, perspectives, List.of(),
                List.of());
    }

    private void saveDesign(String label, String project, String designId, long millis) throws Exception {
        List<RunRecord.DesignItem> items = new ArrayList<>();
        List<String> unmapped = new ArrayList<>();
        if (designId != null) {
            List<String> input = new ArrayList<>();
            body(get(pm, requirementsPath(project))).forEach(r -> {
                input.add(r.get("title").asString());
                input.add(r.get("original_text").asString());
                input.addAll(strings(r.get("acceptance_conditions")));
            });
            Set<String> seen = EvaluationMetrics.numbers(input);
            body(get(pm, "/api/designs/" + designId)).get("items").forEach(i -> items.add(new RunRecord.DesignItem(
                    i.get("code").asString(), i.get("type").asString(), i.get("title").asString(),
                    i.get("body").asString(), strings(i.get("requirement_codes")), EvaluationMetrics
                            .unseenNumbers(seen, i.get("title").asString(), i.get("body").asString()))));
            body(get(pm, "/api/designs/" + designId + "/traceability")).forEach(row -> {
                if (!row.get("mapped").asBoolean()) {
                    unmapped.add(row.get("requirement_code").asString());
                }
            });
        }
        save(label, RunRecord.Step.DESIGN, project, millis, List.of(), List.of(), List.of(), items, unmapped);
    }

    /** Takes status and attempts from the run log and the answers from what the recording client saw. */
    private void save(String label, RunRecord.Step step, String project, long millis,
            List<RunRecord.Finding> findings, List<RunRecord.Candidate> candidates, List<String> perspectives,
            List<RunRecord.DesignItem> items, List<String> unmapped) {
        String purpose = step == RunRecord.Step.ANALYSIS ? "REQUIREMENT_ANALYSIS" : "BASIC_DESIGN_GENERATION";
        Map<String, Object> run = jdbc.queryForMap("""
                SELECT a.id, a.model, a.input_summary, r.status, r.reason_code
                FROM agent_runs a LEFT JOIN agent_run_results r ON r.agent_run_id = a.id
                WHERE a.project_id = ?::uuid AND a.purpose = ?
                """, project, purpose);
        List<Call> calls = recording.ofRun();
        List<RunRecord.Attempt> attempts = jdbc.query("""
                SELECT attempt_no, failure_class, validation_message, input_tokens, output_tokens,
                       extract(epoch FROM finished_at - started_at) AS seconds
                FROM agent_run_attempts WHERE agent_run_id = ? ORDER BY attempt_no
                """, (row, i) -> new RunRecord.Attempt(row.getInt("attempt_no"), row.getString("failure_class"),
                        row.getString("validation_message"), row.getObject("input_tokens", Long.class),
                        row.getObject("output_tokens", Long.class), row.getDouble("seconds"),
                        i < calls.size() ? calls.get(i).text() : null),
                run.get("id"));
        String status = run.get("status") == null ? "INTERRUPTED" : (String) run.get("status");
        RunRecord record = new RunRecord(label, step, (String) run.get("input_summary"), (String) run.get("model"),
                status, (String) run.get("reason_code"), millis, attempts, findings, candidates, perspectives, items,
                unmapped);
        folder.run(record);
        folder.meta(folder.meta().with(recording.answered(), recording.calls(), false, stopped, notStarted));
        // Progress only: no number that could tell the versions apart before the judging
        System.out.println("eval " + record.fileName().replace(".json", "") + ": " + status + " (AI calls so far "
                + recording.calls() + "/" + CALL_LIMIT + ")");

        // An HTTP error without an answer, such as a wrong key or no credit, would fail every later run too
        calls.stream()
                .filter(c -> c.clientError() != null)
                .findFirst()
                .ifPresent(c -> stopped = c.clientError());
    }

    private static List<String> strings(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private static long millisSince(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    /** What the client saw of one call. {@code clientError} is set for an HTTP error that ends the evaluation. */
    record Call(String text, String clientError) {
    }

    /** Stands before the application's client: counts every call, keeps the answers and enforces the limit. */
    static class RecordingLlm implements LlmClient {

        LlmClient delegate;
        private final List<Call> ofRun = new ArrayList<>();
        private int calls;
        private boolean answered;
        private Runnable firstAnswer = () -> {
        };

        RecordingLlm(LlmClient delegate) {
            this.delegate = delegate;
        }

        synchronized void start(Runnable onFirstAnswer) {
            calls = 0;
            answered = false;
            ofRun.clear();
            firstAnswer = onFirstAnswer;
        }

        synchronized void beginRun() {
            ofRun.clear();
        }

        synchronized List<Call> ofRun() {
            return List.copyOf(ofRun);
        }

        synchronized int calls() {
            return calls;
        }

        synchronized boolean answered() {
            return answered;
        }

        @Override
        public LlmResponse complete(LlmRequest request) {
            synchronized (this) {
                if (calls >= CALL_LIMIT) {
                    throw new IllegalStateException("The call limit of the evaluation is used up");
                }
                calls++;
            }
            try {
                LlmResponse response = delegate.complete(request);
                record(new Call(response.text(), null), true);
                return response;
            } catch (LlmException e) {
                String failure = e.getFailureClass().name();
                boolean answer = RunRecord.isAnswer(failure, e.getInputTokens());
                record(new Call(null, !answer && failure.equals("CLIENT_ERROR") ? e.getMessage() : null), answer);
                throw e;
            }
        }

        private synchronized void record(Call call, boolean answer) {
            ofRun.add(call);
            if (answer && !answered) {
                answered = true;
                firstAnswer.run();
            }
        }

        @Override
        public String model() {
            return delegate.model();
        }

        @Override
        public boolean isConfigured() {
            return delegate.isConfigured();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Recording {

        @Bean
        @Primary
        RecordingLlm recordingLlm(@Qualifier("llmClient") LlmClient delegate) {
            return new RecordingLlm(delegate);
        }
    }
}
