package com.insectwood.devflow.agent.design;

import java.util.ArrayList;
import java.util.List;

import com.insectwood.devflow.llm.FakeResponder;
import com.insectwood.devflow.llm.LlmRequest;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The answer of {@code LLM_MODE=fake}: one item of each type, marked as fake. A first generation leaves
 * the last requirement uncovered on purpose, so that the unmapped marking and its resolution by
 * regeneration can be shown without a key.
 */
@Component
class FakeDesignResponder implements FakeResponder {

    private static final String MARK = "【ダミー】";
    private static final String OPEN = "<data_requirements>";
    private static final String CLOSE = "</data_requirements>";
    private static final String PREVIOUS = "<data_previous_design>";

    private final ObjectMapper objectMapper;

    FakeDesignResponder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String agentType() {
        return "DESIGN";
    }

    @Override
    public String respond(LlmRequest request) {
        String user = request.user();
        String data = user.substring(user.indexOf(OPEN) + OPEN.length(), user.indexOf(CLOSE));
        List<String> codes = new ArrayList<>(objectMapper.readTree(data).valueStream()
                .map((JsonNode requirement) -> requirement.get("code").asString())
                .toList());
        boolean regeneration = user.contains(PREVIOUS);
        if (!regeneration && codes.size() > 1) {
            codes.remove(codes.size() - 1);
        }
        String[] titles = {"入力画面", "登録API", "データテーブル", "登録処理"};
        List<BasicDesignAgent.Item> items = new ArrayList<>();
        for (ItemType type : ItemType.values()) {
            List<String> covered = new ArrayList<>();
            for (int i = type.ordinal(); i < codes.size(); i += ItemType.values().length) {
                covered.add(codes.get(i));
            }
            if (covered.isEmpty()) {
                covered.add(codes.get(0));
            }
            items.add(new BasicDesignAgent.Item(type, MARK + titles[type.ordinal()],
                    MARK + (regeneration ? "再生成した" : "生成した") + "設計内容です。", covered));
        }
        return objectMapper.writeValueAsString(new BasicDesignAgent.Output(items));
    }
}
