package com.scamshield.feedback;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class FeedbackDtos {

    private FeedbackDtos() {}

    public record FeedbackRequest(
            String reportedVerdict,
            @Size(max = 500, message = "Comment cannot exceed 500 characters.")
            String comment
    ) {}

    public record FeedbackResponse(
            UUID id,
            UUID scanId,
            String reportedVerdict,
            String comment,
            String status,
            Instant createdAt
    ) {
        public static FeedbackResponse from(ScanFeedback fb) {
            return new FeedbackResponse(
                    fb.getId(),
                    fb.getScan().getId(),
                    fb.getReportedVerdict() == null ? null : fb.getReportedVerdict().name(),
                    fb.getComment(),
                    fb.getStatus().name(),
                    fb.getCreatedAt()
            );
        }
    }

    public record UpdateFeedbackRequest(
            @NotBlank(message = "Status is required.")
            String status,
            @Size(max = 500, message = "Admin note cannot exceed 500 characters.")
            String adminNote
    ) {}

    public record AdminFeedbackItem(
            UUID id,
            UUID scanId,
            String reportedVerdict,
            String comment,
            String status,
            String adminNote,
            Instant createdAt,
            Instant reviewedAt,
            String scanVerdict,
            int riskScore,
            String scamType,
            String maskedPreview,
            String userEmail
    ) {
        public static AdminFeedbackItem from(ScanFeedback fb) {
            String text = fb.getScan().getMaskedText();
            String preview = text.length() <= 140 ? text : text.substring(0, 137) + "...";
            return new AdminFeedbackItem(
                    fb.getId(),
                    fb.getScan().getId(),
                    fb.getReportedVerdict() == null ? null : fb.getReportedVerdict().name(),
                    fb.getComment(),
                    fb.getStatus().name(),
                    fb.getAdminNote(),
                    fb.getCreatedAt(),
                    fb.getReviewedAt(),
                    fb.getScan().getVerdict().name(),
                    fb.getScan().getRiskScore(),
                    fb.getScan().getScamType(),
                    preview,
                    fb.getUser().getEmail()
            );
        }
    }

    public record AdminFeedbackList(List<AdminFeedbackItem> content) {}
}
