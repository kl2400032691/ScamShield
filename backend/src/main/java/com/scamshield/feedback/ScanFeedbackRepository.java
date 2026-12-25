package com.scamshield.feedback;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScanFeedbackRepository extends JpaRepository<ScanFeedback, UUID> {

    boolean existsByScanIdAndUserId(UUID scanId, UUID userId);

    @Query("SELECT f.scan.id FROM ScanFeedback f WHERE f.user.id = :userId AND f.scan.id IN :scanIds")
    Set<UUID> findScanIdsWithFeedback(@Param("userId") UUID userId, @Param("scanIds") Collection<UUID> scanIds);

    void deleteByScanId(UUID scanId);

    @Query("""
            SELECT f FROM ScanFeedback f
            JOIN FETCH f.scan
            JOIN FETCH f.user
            WHERE f.status = :status
            ORDER BY f.createdAt DESC
            """)
    List<ScanFeedback> findByStatusWithDetails(@Param("status") FeedbackStatus status);
}
