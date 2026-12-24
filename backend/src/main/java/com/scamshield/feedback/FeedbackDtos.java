package com.scamshield.feedback;

import jakarta.validation.constraints.Size;
import java.time.Instant;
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
}
