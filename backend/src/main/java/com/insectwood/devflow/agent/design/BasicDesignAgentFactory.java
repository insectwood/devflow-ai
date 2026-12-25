package com.insectwood.devflow.agent.design;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.insectwood.devflow.agent.PromptData;
import com.insectwood.devflow.workflow.ApprovalQueryService;
import com.insectwood.devflow.workflow.DesignWorkflowService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Holds what every run shares and makes the agent of one run. Nothing here depends on a request. */
@Component
class BasicDesignAgentFactory {

    /** The leading comment of the prompt file: version and history, not sent to the model. */
    private static final Pattern HEADER = Pattern.compile("\\A<!--(.*?)-->\\s*", Pattern.DOTALL);
    private static final Pattern VERSION = Pattern.compile("^Version: (\\S+)$", Pattern.MULTILINE);

    private final DesignWorkflowService workflow;
    private final ApprovalQueryService gates;
    private final PromptData promptData;
    private final DesignDocumentRepository documents;
    private final DesignItemRepository itemRepository;
    private final DesignItemRequirementRepository links;
    private final DesignItems items;
    private final Clock clock;
    private final String instructions;
    private final String promptVersion;
    private final String schema = resource("schemas/basic-design.schema.json");

    BasicDesignAgentFactory(DesignWorkflowService workflow, ApprovalQueryService gates, PromptData promptData,
            DesignDocumentRepository documents, DesignItemRepository itemRepository,
            DesignItemRequirementRepository links, DesignItems items, Clock clock) {
        this.workflow = workflow;
        this.gates = gates;
        this.promptData = promptData;
        this.documents = documents;
        this.itemRepository = itemRepository;
        this.links = links;
        this.items = items;
        this.clock = clock;

        String file = resource("prompts/basic-design.md").replace("\r\n", "\n");
        Matcher header = HEADER.matcher(file);
        Matcher version = header.find() ? VERSION.matcher(header.group(1)) : null;
        if (version == null || !version.find()) {
            throw new IllegalStateException("The design prompt has no version header");
        }
        this.promptVersion = version.group(1);
        this.instructions = file.substring(header.end()).strip();
    }

    /** @param additionalInstructions what the PM asked for in this run, null when nothing */
    BasicDesignAgent create(String additionalInstructions) {
        return new BasicDesignAgent(this, workflow, gates, promptData, clock, additionalInstructions);
    }

    String instructions() {
        return instructions;
    }

    String promptVersion() {
        return promptVersion;
    }

    String schema() {
        return schema;
    }

    DesignDocumentRepository documents() {
        return documents;
    }

    DesignItemRepository itemRepository() {
        return itemRepository;
    }

    DesignItemRequirementRepository links() {
        return links;
    }

    DesignItems items() {
        return items;
    }

    private static String resource(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
