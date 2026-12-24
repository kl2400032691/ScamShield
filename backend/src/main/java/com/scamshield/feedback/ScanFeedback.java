package com.scamshield.feedback;

import com.scamshield.scan.Scan;
import com.scamshield.scan.Verdict;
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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(
        name = "scan_feedback",
        uniqueConstraints = @UniqueConstraint(name = "uq_feedback_scan_user", columnNames = {"scan_id", "user_id"})
)
public class ScanFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scan_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Scan scan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "reported_verdict", length = 20)
    private Verdict reportedVerdict;

    @Column(length = 500)
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeedbackStatus status = FeedbackStatus.OPEN;

    @Column(name = "admin_note", length = 500)
    private String adminNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ScanFeedback() {}

    public ScanFeedback(Scan scan, User user, Verdict reportedVerdict, String comment) {
        this.scan = scan;
        this.user = user;
        this.reportedVerdict = reportedVerdict;
        this.comment = comment;
        this.status = FeedbackStatus.OPEN;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Scan getScan() { return scan; }
    public User getUser() { return user; }
    public Verdict getReportedVerdict() { return reportedVerdict; }
    public String getComment() { return comment; }
    public FeedbackStatus getStatus() { return status; }
    public String getAdminNote() { return adminNote; }
    public User getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void markReviewed(FeedbackStatus newStatus, String adminNote, User admin) {
        this.status = newStatus;
        this.adminNote = adminNote;
        this.reviewedBy = admin;
        this.reviewedAt = Instant.now();
    }
}
