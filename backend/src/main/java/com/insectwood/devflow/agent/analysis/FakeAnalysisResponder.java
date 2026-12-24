package com.insectwood.devflow.agent.analysis;

import java.util.ArrayList;
import java.util.List;

import com.insectwood.devflow.llm.FakeResponder;
import com.insectwood.devflow.llm.LlmRequest;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The answer of {@code LLM_MODE=fake}: it matches the requirements of the prompt and is marked as fake. */
@Component
class FakeAnalysisResponder implements FakeResponder {

    private static final String MARK = "【ダミー】";
    private static final String OPEN = "<data_requirements>";
    private static final String CLOSE = "</data_requirements>";

    private final ObjectMapper objectMapper;

    FakeAnalysisResponder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String agentType() {
        return "REQUIREMENT";
    }

    @Override
    public String respond(LlmRequest request) {
        String user = request.user();
        String data = user.substring(user.indexOf(OPEN) + OPEN.length(), user.indexOf(CLOSE));
        List<String> codes = objectMapper.readTree(data).valueStream()
                .map((JsonNode requirement) -> requirement.get("code").asString())
                .toList();

        List<RequirementAnalysisAgent.Candidate> candidates = new ArrayList<>();
        for (String code : codes) {
            candidates.add(new RequirementAnalysisAgent.Candidate(code, MARK + code + "の正常時の結果を確認できること。"));
            candidates.add(new RequirementAnalysisAgent.Candidate(code, MARK + code + "のエラー時の動作を確認できること。"));
        }
        List<RequirementAnalysisAgent.Finding> findings = List.of(
                new RequirementAnalysisAgent.Finding(FindingKind.AMBIGUOUS, Severity.WARN,
                        MARK + "条件が明確ではありません。判断基準を決めてください。", List.of(codes.get(0))),
                new RequirementAnalysisAgent.Finding(FindingKind.MISSING, Severity.INFO,
                        MARK + "権限に関する要件がありません。誰が操作できるかを決めてください。", List.of()));
        return objectMapper.writeValueAsString(
                new RequirementAnalysisAgent.Output(findings, candidates, List.of(MARK + "機能の抜け漏れ", MARK + "権限")));
    }
}
