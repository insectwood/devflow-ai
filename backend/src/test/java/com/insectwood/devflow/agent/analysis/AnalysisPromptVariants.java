package com.insectwood.devflow.agent.analysis;

import com.insectwood.devflow.agent.Agent;
import com.insectwood.devflow.agent.PromptData;
import com.insectwood.devflow.project.DeliverableStatusPort;
import com.insectwood.devflow.requirement.RequirementService;
import org.springframework.beans.factory.BeanFactory;

/** The analysis agent with an earlier prompt, for the evaluation only (DES-FLW-007). */
public final class AnalysisPromptVariants {

    /** The prompt file of commit 7adf2b0, unchanged. */
    public static final String V0_1 = "eval/prompts/requirement-analysis-v0.1.md";

    private AnalysisPromptVariants() {
    }

    /** Everything but the prompt file is what the application uses. */
    public static Agent<?, ?> v01(BeanFactory beans) {
        return new RequirementAnalysisAgent(beans.getBean(RequirementService.class),
                beans.getBean(DeliverableStatusPort.class), beans.getBean(PromptData.class),
                beans.getBean(AnalysisFindingRepository.class), beans.getBean(AcceptanceCandidateRepository.class),
                V0_1);
    }
}
