package com.scamshield.scan;

import com.scamshield.scan.ScanDtos.LinkFindingDto;
import com.scamshield.scan.ScanDtos.RiskyPhraseDto;
import com.scamshield.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Stores a completed scan result using ONLY PII-masked text.
 * Structured lists map directly to PostgreSQL JSONB columns via Hibernate 6.
 */
@Entity
@Table(name = "scans")
public class Scan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "input_type", nullable = false, length = 20)
    private InputType inputType = InputType.TEXT;

    @Column(name = "masked_text", nullable = false, columnDefinition = "TEXT")
    private String maskedText;

    @Column(name = "detected_language", nullable = false, length = 10)
    private String detectedLanguage = "en";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Verdict verdict;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(name = "ml_score", nullable = false)
    private double mlScore;

    @Column(name = "rule_score", nullable = false)
    private int ruleScore;

    @Column(name = "scam_type", nullable = false, length = 40)
    private String scamType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risky_phrases", nullable = false, columnDefinition = "jsonb")
    private List<RiskyPhraseDto> riskyPhrases = List.of();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "reasons", nullable = false, columnDefinition = "jsonb")
    private List<String> reasons = List.of();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "next_steps", nullable = false, columnDefinition = "jsonb")
    private List<String> nextSteps = List.of();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "link_findings", nullable = false, columnDefinition = "jsonb")
    private List<LinkFindingDto> linkFindings = List.of();

    @Column(name = "ai_explanation", columnDefinition = "TEXT")
    private String aiExplanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_provider", nullable = false, length = 30)
    private AiProvider aiProvider = AiProvider.NONE;

    @Column(name = "pii_masked_count", nullable = false)
    private int piiMaskedCount;

    @Column(name = "model_version", nullable = false, length = 40)
    private String modelVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Scan() {}

    public Scan(
            User user,
            InputType inputType,
            String maskedText,
            String detectedLanguage,
            Verdict verdict,
            int riskScore,
            double mlScore,
            int ruleScore,
            String scamType,
            List<RiskyPhraseDto> riskyPhrases,
            List<String> reasons,
            List<String> nextSteps,
            List<LinkFindingDto> linkFindings,
            String aiExplanation,
            AiProvider aiProvider,
            int piiMaskedCount,
            String modelVersion
    ) {
        this.user = user;
        this.inputType = inputType;
        this.maskedText = maskedText;
        this.detectedLanguage = detectedLanguage;
        this.verdict = verdict;
        this.riskScore = riskScore;
        this.mlScore = mlScore;
        this.ruleScore = ruleScore;
        this.scamType = scamType;
        this.riskyPhrases = riskyPhrases;
        this.reasons = reasons;
        this.nextSteps = nextSteps;
        this.linkFindings = linkFindings;
        this.aiExplanation = aiExplanation;
        this.aiProvider = aiProvider;
        this.piiMaskedCount = piiMaskedCount;
        this.modelVersion = modelVersion;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public InputType getInputType() { return inputType; }
    public String getMaskedText() { return maskedText; }
    public String getDetectedLanguage() { return detectedLanguage; }
    public Verdict getVerdict() { return verdict; }
    public int getRiskScore() { return riskScore; }
    public double getMlScore() { return mlScore; }
    public int getRuleScore() { return ruleScore; }
    public String getScamType() { return scamType; }
    public List<RiskyPhraseDto> getRiskyPhrases() { return riskyPhrases; }
    public List<String> getReasons() { return reasons; }
    public List<String> getNextSteps() { return nextSteps; }
    public List<LinkFindingDto> getLinkFindings() { return linkFindings; }
    public String getAiExplanation() { return aiExplanation; }
    public AiProvider getAiProvider() { return aiProvider; }
    public int getPiiMaskedCount() { return piiMaskedCount; }
    public String getModelVersion() { return modelVersion; }
    public Instant getCreatedAt() { return createdAt; }
}
