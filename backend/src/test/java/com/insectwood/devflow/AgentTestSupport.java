package com.insectwood.devflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import com.insectwood.devflow.agent.Agent;
import com.insectwood.devflow.agent.AgentOrchestrator;
import com.insectwood.devflow.agent.GateViolation;
import com.insectwood.devflow.agent.Prompt;
import com.insectwood.devflow.agent.PromptData;
import com.insectwood.devflow.agent.Sleeper;
import com.insectwood.devflow.audit.AgentType;
import com.insectwood.devflow.llm.LlmClient;
import com.insectwood.devflow.llm.LlmException;
import com.insectwood.devflow.llm.LlmRequest;
import com.insectwood.devflow.llm.LlmResponse;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Runs the orchestrator with a test agent, a scripted LLM and a clock that only moves when told to, so
 * that no test calls a real model or waits for time to pass. The HTTP answers come from a controller
 * that exists only here, because no run API exists yet.
 */
@Import(AgentTestSupport.Fixtures.class)
abstract class AgentTestSupport extends ApiTestSupport {

    protected static final String VALID = "{\"answer\":\"確認しました\",\"requirement_codes\":[\"REQ-001\"]}";

    @Autowired
    protected ScriptedLlm llm;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected RecordingSleeper sleeper;

    @Autowired
    protected TestAgent agent;

    protected Session pm;
    protected String project;

    @BeforeEach
    void prepare() throws Exception {
        jdbc.execute("CREATE TABLE IF NOT EXISTS test_agent_outputs (project_id uuid, run_id uuid, answer text)");
        llm.reset();
        clock.set(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        sleeper.waits.clear();
        agent.reset();
        pm = newSession();
        project = newProject(pm);
        newRequirement(pm, project, "受注登録");
    }

    protected static String runsPath(String projectId) {
        return "/api/projects/" + projectId + "/test-runs";
    }

    protected HttpResponse<String> startRun() throws Exception {
        return call(pm, "POST", runsPath(project), null);
    }

    protected CompletableFuture<HttpResponse<String>> startRunAsync() {
        return callAsync(pm, "POST", runsPath(project), null);
    }

    protected static HttpResponse<String> await(CompletableFuture<HttpResponse<String>> request) {
        return request.orTimeout(30, TimeUnit.SECONDS).join();
    }

    protected List<Map<String, Object>> runs() {
        return jdbc.queryForList("SELECT * FROM agent_runs WHERE project_id = ?::uuid ORDER BY started_at", project);
    }

    /** The only run of the project. */
    protected UUID runId() {
        List<Map<String, Object>> runs = runs();
        assertThat(runs).hasSize(1);
        return (UUID) runs.get(0).get("id");
    }

    protected Map<String, Object> result(UUID runId) {
        return jdbc.queryForMap("SELECT * FROM agent_run_results WHERE agent_run_id = ?", runId);
    }

    protected List<Map<String, Object>> attempts(UUID runId) {
        return jdbc.queryForList("SELECT * FROM agent_run_attempts WHERE agent_run_id = ? ORDER BY attempt_no",
                runId);
    }

    protected UUID activeRunId() {
        return jdbc.queryForObject("SELECT active_run_id FROM projects WHERE id = ?::uuid", UUID.class, project);
    }

    protected List<String> savedAnswers() {
        return jdbc.queryForList("SELECT answer FROM test_agent_outputs WHERE project_id = ?::uuid", String.class,
                project);
    }

    protected static LlmException failure(LlmException.FailureClass failureClass) {
        return new LlmException(failureClass, "test");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Fixtures {

        @Bean
        @Primary
        ScriptedLlm scriptedLlm() {
            return new ScriptedLlm();
        }

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }

        @Bean
        @Primary
        RecordingSleeper recordingSleeper(MutableClock clock) {
            return new RecordingSleeper(clock);
        }

        @Bean
        TestAgent testAgent(JdbcTemplate jdbc, PromptData data) {
            return new TestAgent(jdbc, data);
        }

        @Bean
        TestRunController testRunController(AgentOrchestrator orchestrator, TestAgent agent) {
            return new TestRunController(orchestrator, agent);
        }
    }

    @TestComponent
    @RestController
    static class TestRunController {

        private final AgentOrchestrator orchestrator;
        private final TestAgent agent;

        TestRunController(AgentOrchestrator orchestrator, TestAgent agent) {
            this.orchestrator = orchestrator;
            this.agent = agent;
        }

        @PostMapping("/api/projects/{projectId}/test-runs")
        ResponseEntity<Map<String, UUID>> run(@AuthenticationPrincipal UUID userId, @PathVariable UUID projectId) {
            var run = orchestrator.run(agent, projectId, userId);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("run_id", run.runId()));
        }
    }

    record Input(List<Map<String, Object>> requirements) {
    }

    record Output(String answer, List<String> requirementCodes) {
    }

    static class TestAgent implements Agent<Input, Output> {

        private static final String SCHEMA = """
                {"type": "object", "additionalProperties": false, "required": ["answer", "requirement_codes"],
                 "properties": {
                   "answer": {"type": "string", "maxLength": 100},
                   "requirement_codes": {"type": "array", "items": {"type": "string"}}}}
                """;

        private final JdbcTemplate jdbc;
        private final PromptData data;

        volatile GateViolation violation;
        volatile boolean failSave;
        /** Extra prompt characters, to go over the input limit. */
        volatile int padding;

        TestAgent(JdbcTemplate jdbc, PromptData data) {
            this.jdbc = jdbc;
            this.data = data;
        }

        void reset() {
            violation = null;
            failSave = false;
            padding = 0;
        }

        @Override
        public AgentType type() {
            return AgentType.REQUIREMENT;
        }

        @Override
        public String purpose() {
            return "TEST_PURPOSE";
        }

        @Override
        public Input readInput(UUID projectId) {
            return new Input(jdbc.queryForList(
                    "SELECT code, title FROM requirements WHERE project_id = ? ORDER BY code", projectId));
        }

        @Override
        public String inputSummary(Input input) {
            return "requirements=" + input.requirements().size();
        }

        @Override
        public Optional<GateViolation> checkGate(UUID projectId) {
            return Optional.ofNullable(violation);
        }

        @Override
        public Prompt prompt(Input input) {
            return new Prompt("Test agent.", data.block("requirements", input.requirements()) + "x".repeat(padding));
        }

        @Override
        public String schema() {
            return SCHEMA;
        }

        @Override
        public Class<Output> outputType() {
            return Output.class;
        }

        @Override
        public List<String> validateReferences(Input input, Output output) {
            List<Object> codes = input.requirements().stream().map(r -> r.get("code")).toList();
            List<String> errors = new ArrayList<>();
            for (int i = 0; i < output.requirementCodes().size(); i++) {
                if (!codes.contains(output.requirementCodes().get(i))) {
                    errors.add("/requirement_codes/" + i + ": unknown requirement code");
                }
            }
            return errors;
        }

        @Override
        public void save(UUID projectId, UUID runId, Input input, Output output) {
            jdbc.update("INSERT INTO test_agent_outputs VALUES (?, ?, ?)", projectId, runId, output.answer());
            if (failSave) {
                throw new IllegalStateException("save failed");
            }
        }
    }

    /** A call that stays inside the LLM until the test releases it. */
    static class Hold {

        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);

        void awaitCall() {
            await(entered);
        }

        void release() {
            released.countDown();
        }

        private static void await(CountDownLatch latch) {
            try {
                assertThat(latch.await(30, TimeUnit.SECONDS)).isTrue();
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    static class ScriptedLlm implements LlmClient {

        final List<LlmRequest> requests = new ArrayList<>();
        private final Deque<Function<LlmRequest, LlmResponse>> script = new ArrayDeque<>();
        volatile boolean configured = true;

        synchronized void reset() {
            requests.clear();
            script.clear();
            configured = true;
        }

        synchronized ScriptedLlm then(Function<LlmRequest, LlmResponse> step) {
            script.add(step);
            return this;
        }

        ScriptedLlm answer(String text) {
            return then(request -> response(text));
        }

        ScriptedLlm fail(RuntimeException failure) {
            return then(request -> {
                throw failure;
            });
        }

        Hold hold(String text) {
            Hold hold = new Hold();
            then(request -> {
                hold.entered.countDown();
                Hold.await(hold.released);
                return response(text);
            });
            return hold;
        }

        static LlmResponse response(String text) {
            return new LlmResponse(text, "end_turn", 100, 20);
        }

        @Override
        public LlmResponse complete(LlmRequest request) {
            Function<LlmRequest, LlmResponse> step;
            synchronized (this) {
                requests.add(request);
                step = script.poll();
            }
            if (step == null) {
                throw new AssertionError("Unexpected LLM call");
            }
            return step.apply(request);
        }

        @Override
        public String model() {
            return "scripted";
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }
    }

    static class MutableClock extends Clock {

        private volatile Instant now = Instant.now();

        void set(Instant instant) {
            now = instant;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }
    }

    static class RecordingSleeper implements Sleeper {

        final List<Duration> waits = new ArrayList<>();
        private final MutableClock clock;

        RecordingSleeper(MutableClock clock) {
            this.clock = clock;
        }

        @Override
        public void sleep(Duration duration) {
            waits.add(duration);
            clock.advance(duration);
        }
    }
}
