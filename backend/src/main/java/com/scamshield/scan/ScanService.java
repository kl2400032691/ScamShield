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
import java.util.List;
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
        String language = (request.language() == null || request.language().isBlank())
                ? "en"
                : request.language().trim().toLowerCase();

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
