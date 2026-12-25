package com.scamshield.scan;

import com.scamshield.ai.GeminiExplanationService;
import com.scamshield.common.ApiException;
import com.scamshield.feedback.ScanFeedbackRepository;
import com.scamshield.ml.MlClient;
import com.scamshield.ml.MlDtos.MlAnalyzeResponse;
import com.scamshield.scan.ScanDtos.CreateScanRequest;
import com.scamshield.scan.ScanDtos.LinkFindingDto;
import com.scamshield.scan.ScanDtos.PageResponse;
import com.scamshield.scan.ScanDtos.RiskyPhraseDto;
import com.scamshield.scan.ScanDtos.ScanResponse;
import com.scamshield.security.RateLimitService;
import com.scamshield.user.User;
import com.scamshield.user.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScanService {

    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("en", "hi", "te");
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/jpg", "image/webp", "image/pjpeg"
    );
    private static final Map<String, String> SCREENSHOT_SIGNAL_REASONS = Map.of(
            "PAYMENT_SUCCESS_CLAIM",
            "The screenshot text claims a payment succeeded. Screenshots can be edited and do not prove money arrived.",
            "PENDING_OR_FAILED",
            "The screenshot text also mentions pending, failed, or processing, which conflicts with a success claim.",
            "QR_OR_COLLECT_REQUEST",
            "The screenshot mentions a QR code or UPI collect request. You never need to scan a QR code to receive money."
    );

    private final ScanRepository scanRepository;
    private final UserRepository userRepository;
    private final ScanFeedbackRepository feedbackRepository;
    private final PiiMasker piiMasker;
    private final MlClient mlClient;
    private final GeminiExplanationService geminiService;
    private final RateLimitService rateLimitService;

    public ScanService(
            ScanRepository scanRepository,
            UserRepository userRepository,
            ScanFeedbackRepository feedbackRepository,
            PiiMasker piiMasker,
            MlClient mlClient,
            GeminiExplanationService geminiService,
            RateLimitService rateLimitService
    ) {
        this.scanRepository = scanRepository;
        this.userRepository = userRepository;
        this.feedbackRepository = feedbackRepository;
        this.piiMasker = piiMasker;
        this.mlClient = mlClient;
        this.geminiService = geminiService;
        this.rateLimitService = rateLimitService;
    }

    @Transactional
    public ScanResponse createScan(UUID userId, CreateScanRequest request) {
        // 1. Rate-limit scan requests per user (429 if exceeded)
        rateLimitService.checkScanAllowed(userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found."));

        // 2. Mask phone numbers, bank accounts, and UPI IDs BEFORE calling ML/Gemini or saving to DB
        PiiMasker.MaskResult maskResult = piiMasker.mask(request.message().trim());
        String language = normalizeLanguage(request.language());

        // 3. Call internal Python FastAPI ML service using masked text only
        MlAnalyzeResponse ml = mlClient.analyzeText(maskResult.maskedText(), language);

        // 4. Optional friendly explanation via Gemini (gracefully skipped if API key is empty)
        Optional<String> aiText = geminiService.generateFriendlyExplanation(
                maskResult.maskedText(),
                ml.verdict(),
                ml.riskScore(),
                ml.scamType(),
                ml.reasons() == null ? List.of() : ml.reasons()
        );

        List<RiskyPhraseDto> riskyPhrases = ml.riskyPhrases() == null ? List.of() :
                ml.riskyPhrases().stream()
                        .map(p -> new RiskyPhraseDto(p.phrase(), p.category(), p.reason()))
                        .toList();

        List<LinkFindingDto> linkFindings = ml.linkFindings() == null ? List.of() :
                ml.linkFindings().stream()
                        .map(l -> new LinkFindingDto(l.url(), l.flags(), l.riskLevel()))
                        .toList();

        Scan scan = new Scan(
                user,
                InputType.TEXT,
                maskResult.maskedText(),
                ml.detectedLanguage() == null ? language : ml.detectedLanguage(),
                Verdict.valueOf(ml.verdict()),
                ml.riskScore(),
                ml.mlScore(),
                ml.ruleScore(),
                ml.scamType(),
                riskyPhrases,
                ml.reasons() == null ? List.of() : ml.reasons(),
                ml.nextSteps() == null ? List.of() : ml.nextSteps(),
                linkFindings,
                aiText.orElse(null),
                aiText.isPresent() ? AiProvider.GEMINI : AiProvider.NONE,
                maskResult.maskedCount(),
                ml.modelVersion()
        );

        scan = scanRepository.save(scan);
        return ScanResponse.from(scan, false);
    }

    @Transactional
    public ScanResponse createScreenshotScan(UUID userId, byte[] imageBytes, String filename, String contentType, String language) {
        rateLimitService.checkScanAllowed(userId);

        if (imageBytes == null || imageBytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a screenshot to analyze.");
        }
        String mediaType = contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase();
        if (!ALLOWED_IMAGE_TYPES.contains(mediaType)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use a PNG, JPEG, or WebP screenshot.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found."));

        String normalizedLanguage = normalizeLanguage(language);
        var ocr = mlClient.extractScreenshotText(imageBytes, filename);
        String extracted = ocr.extractedText() == null ? "" : ocr.extractedText().trim();
        if (extracted.length() < 5) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Could not read enough text from this screenshot. Paste the message instead."
            );
        }

        PiiMasker.MaskResult maskResult = piiMasker.mask(extracted);
        if (maskResult.maskedText().trim().length() < 5) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Could not read enough text from this screenshot. Paste the message instead."
            );
        }

        MlAnalyzeResponse ml = mlClient.analyzeText(maskResult.maskedText(), normalizedLanguage);
        Optional<String> aiText = geminiService.generateFriendlyExplanation(
                maskResult.maskedText(),
                ml.verdict(),
                ml.riskScore(),
                ml.scamType(),
                ml.reasons() == null ? List.of() : ml.reasons()
        );

        List<RiskyPhraseDto> riskyPhrases = ml.riskyPhrases() == null ? List.of() :
                ml.riskyPhrases().stream()
                        .map(p -> new RiskyPhraseDto(p.phrase(), p.category(), p.reason()))
                        .toList();
        List<LinkFindingDto> linkFindings = ml.linkFindings() == null ? List.of() :
                ml.linkFindings().stream()
                        .map(l -> new LinkFindingDto(l.url(), l.flags(), l.riskLevel()))
                        .toList();

        List<String> reasons = new ArrayList<>(ml.reasons() == null ? List.of() : ml.reasons());
        if (ocr.signals() != null) {
            for (String signal : ocr.signals()) {
                String reason = SCREENSHOT_SIGNAL_REASONS.get(signal);
                if (reason != null && !reasons.contains(reason)) {
                    reasons.add(reason);
                }
            }
        }

        Scan scan = new Scan(
                user,
                InputType.SCREENSHOT,
                maskResult.maskedText(),
                ml.detectedLanguage() == null ? normalizedLanguage : ml.detectedLanguage(),
                Verdict.valueOf(ml.verdict()),
                ml.riskScore(),
                ml.mlScore(),
                ml.ruleScore(),
                ml.scamType(),
                riskyPhrases,
                reasons,
                ml.nextSteps() == null ? List.of() : ml.nextSteps(),
                linkFindings,
                aiText.orElse(null),
                aiText.isPresent() ? AiProvider.GEMINI : AiProvider.NONE,
                maskResult.maskedCount(),
                ml.modelVersion()
        );
        scan = scanRepository.save(scan);
        return ScanResponse.from(scan, false);
    }

    private String normalizeLanguage(String language) {
        if (language == null || language.isBlank()) {
            return "en";
        }
        String code = language.trim().toLowerCase();
        if (!SUPPORTED_LANGUAGES.contains(code)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Language must be en, hi, or te.");
        }
        return code;
    }

    @Transactional(readOnly = true)
    public PageResponse<ScanResponse> listUserScans(UUID userId, int page, int size, String verdictFilter) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<Scan> result;
        if (verdictFilter != null && !verdictFilter.isBlank()) {
            Verdict verdict;
            try {
                verdict = Verdict.valueOf(verdictFilter.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid verdict filter. Use SAFE, SUSPICIOUS, or LIKELY_SCAM.");
            }
            result = scanRepository.findByUserIdAndVerdictOrderByCreatedAtDesc(userId, verdict, pageable);
        } else {
            result = scanRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }

        List<UUID> scanIds = result.getContent().stream().map(Scan::getId).toList();
        Set<UUID> feedbackScanIds = scanIds.isEmpty()
                ? Set.of()
                : feedbackRepository.findScanIdsWithFeedback(userId, scanIds);

        List<ScanResponse> items = result.getContent().stream()
                .map(s -> ScanResponse.from(s, feedbackScanIds.contains(s.getId())))
                .toList();

        return new PageResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public ScanResponse getUserScan(UUID userId, UUID scanId) {
        // Return 404 whether missing or owned by another user (prevents IDOR existence probing)
        Scan scan = scanRepository.findByIdAndUserId(scanId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Scan not found."));
        boolean feedbackSubmitted = feedbackRepository.existsByScanIdAndUserId(scanId, userId);
        return ScanResponse.from(scan, feedbackSubmitted);
    }

    @Transactional
    public void deleteUserScan(UUID userId, UUID scanId) {
        Scan scan = scanRepository.findByIdAndUserId(scanId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Scan not found."));
        // Explicitly remove feedback before deleting scan so deletes work
        // cleanly across both PostgreSQL (ON DELETE CASCADE) and JPA/H2 tests.
        feedbackRepository.deleteByScanId(scanId);
        scanRepository.delete(scan);
    }
}
