package com.scamshield.feedback;

import com.scamshield.common.ApiException;
import com.scamshield.feedback.FeedbackDtos.AdminFeedbackItem;
import com.scamshield.feedback.FeedbackDtos.AdminFeedbackList;
import com.scamshield.feedback.FeedbackDtos.FeedbackRequest;
import com.scamshield.feedback.FeedbackDtos.FeedbackResponse;
import com.scamshield.feedback.FeedbackDtos.UpdateFeedbackRequest;
import com.scamshield.scan.Scan;
import com.scamshield.scan.ScanRepository;
import com.scamshield.scan.Verdict;
import com.scamshield.user.User;
import com.scamshield.user.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeedbackService {

    private final ScanRepository scanRepository;
    private final UserRepository userRepository;
    private final ScanFeedbackRepository feedbackRepository;

    public FeedbackService(
            ScanRepository scanRepository,
            UserRepository userRepository,
            ScanFeedbackRepository feedbackRepository
    ) {
        this.scanRepository = scanRepository;
        this.userRepository = userRepository;
        this.feedbackRepository = feedbackRepository;
    }

    @Transactional
    public FeedbackResponse submitFeedback(UUID userId, UUID scanId, FeedbackRequest request) {
        Scan scan = scanRepository.findByIdAndUserId(scanId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Scan not found."));

        if (feedbackRepository.existsByScanIdAndUserId(scanId, userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "You already submitted feedback for this scan.");
        }

        Verdict reportedVerdict = null;
        if (request.reportedVerdict() != null && !request.reportedVerdict().isBlank()) {
            try {
                reportedVerdict = Verdict.valueOf(request.reportedVerdict().trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid reportedVerdict. Use SAFE, SUSPICIOUS, or LIKELY_SCAM.");
            }
        }

        User user = userRepository.getReferenceById(userId);
        String comment = request.comment() == null ? null : request.comment().trim();
        ScanFeedback feedback = feedbackRepository.save(new ScanFeedback(scan, user, reportedVerdict, comment));
        return FeedbackResponse.from(feedback);
    }
}
