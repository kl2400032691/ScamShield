package com.scamshield.scan;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ScanDtos {

    public static final String DISCLAIMER_TEXT =
            "This result is an automated estimate and may be wrong. Always verify directly with the official organization.";

    public static final String SCREENSHOT_WARNING =
            "A screenshot can never prove that a payment actually happened. Always check your bank/UPI app directly.";

    private ScanDtos() {}

    public record CreateScanRequest(
            @NotBlank(message = "Message text is required.")
            @Size(min = 5, max = 2000, message = "Message text must be between 5 and 2000 characters.")
            String message,

            @Size(max = 10, message = "Language code is too long.")
            String language
    ) {}

    public record RiskyPhraseDto(String phrase, String category, String reason) {}

    public record LinkFindingDto(String url, List<String> flags, String riskLevel) {}

    public record ScanResponse(
            UUID id,
            String inputType,
            String maskedText,
            String detectedLanguage,
            String verdict,
            int riskScore,
            double mlScore,
            int ruleScore,
            String scamType,
            List<RiskyPhraseDto> riskyPhrases,
            List<String> reasons,
            List<String> nextSteps,
            List<LinkFindingDto> linkFindings,
            String aiExplanation,
            String aiProvider,
            int piiMaskedCount,
            String modelVersion,
            String disclaimer,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            String screenshotWarning,
            Instant createdAt,
            boolean feedbackSubmitted
    ) {
        public static ScanResponse from(Scan scan, boolean feedbackSubmitted) {
            String warning = scan.getInputType() == InputType.SCREENSHOT ? SCREENSHOT_WARNING : null;
            return from(scan, feedbackSubmitted, warning);
        }

        public static ScanResponse from(Scan scan, boolean feedbackSubmitted, String screenshotWarning) {
            return new ScanResponse(
                    scan.getId(),
                    scan.getInputType().name(),
                    scan.getMaskedText(),
                    scan.getDetectedLanguage(),
                    scan.getVerdict().name(),
                    scan.getRiskScore(),
                    scan.getMlScore(),
                    scan.getRuleScore(),
                    scan.getScamType(),
                    scan.getRiskyPhrases(),
                    scan.getReasons(),
                    scan.getNextSteps(),
                    scan.getLinkFindings(),
                    scan.getAiExplanation(),
                    scan.getAiProvider().name(),
                    scan.getPiiMaskedCount(),
                    scan.getModelVersion(),
                    DISCLAIMER_TEXT,
                    screenshotWarning,
                    scan.getCreatedAt(),
                    feedbackSubmitted
            );
        }
    }

    public record PageResponse<T>(
            List<T> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}
