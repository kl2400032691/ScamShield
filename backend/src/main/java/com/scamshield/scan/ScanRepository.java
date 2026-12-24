package com.scamshield.scan;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Every query is strictly scoped by userId so users can access only their own data.
 */
public interface ScanRepository extends JpaRepository<Scan, UUID> {

    Page<Scan> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<Scan> findByUserIdAndVerdictOrderByCreatedAtDesc(UUID userId, Verdict verdict, Pageable pageable);

    Optional<Scan> findByIdAndUserId(UUID id, UUID userId);

    List<Scan> findTop5ByUserIdOrderByCreatedAtDesc(UUID userId);

    long countByUserId(UUID userId);

    @Query("SELECT COALESCE(AVG(s.riskScore), 0.0) FROM Scan s WHERE s.user.id = :userId")
    double averageRiskScoreByUserId(@Param("userId") UUID userId);

    @Query("SELECT s.verdict, COUNT(s) FROM Scan s WHERE s.user.id = :userId GROUP BY s.verdict")
    List<Object[]> countByVerdictForUser(@Param("userId") UUID userId);

    @Query("SELECT s.scamType, COUNT(s) FROM Scan s WHERE s.user.id = :userId GROUP BY s.scamType ORDER BY COUNT(s) DESC")
    List<Object[]> countByScamTypeForUser(@Param("userId") UUID userId);
}
