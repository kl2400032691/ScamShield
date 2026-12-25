package com.scamshield.ml;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Snake-case DTOs matching the internal FastAPI ML service contract.
 */
public final class MlDtos {

    private MlDtos() {}

    public record MlAnalyzeRequest(String text, String language) {}

    public record MlRiskyPhrase(String phrase, String category, String reason) {}

    public record MlLinkFinding(
            String url,
            List<String> flags,
            @JsonProperty("risk_level") String riskLevel
    ) {}

    public record MlAnalyzeResponse(
            String verdict,
            @JsonProperty("risk_score") int riskScore,
            @JsonProperty("ml_score") double mlScore,
            @JsonProperty("rule_score") int ruleScore,
            @JsonProperty("scam_type") String scamType,
            @JsonProperty("detected_language") String detectedLanguage,
            @JsonProperty("risky_phrases") List<MlRiskyPhrase> riskyPhrases,
            List<String> reasons,
            @JsonProperty("next_steps") List<String> nextSteps,
            @JsonProperty("link_findings") List<MlLinkFinding> linkFindings,
            @JsonProperty("model_version") String modelVersion
    ) {}

    public record MlOcrResponse(
            @JsonProperty("extracted_text") String extractedText,
            List<String> signals,
            String warning
    ) {}
}
