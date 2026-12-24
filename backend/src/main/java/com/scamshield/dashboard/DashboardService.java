package com.scamshield.dashboard;

import com.scamshield.dashboard.DashboardDtos.DashboardSummary;
import com.scamshield.dashboard.DashboardDtos.RecentScanSummary;
import com.scamshield.dashboard.DashboardDtos.ScamTypeCount;
import com.scamshield.dashboard.DashboardDtos.VerdictCount;
import com.scamshield.scan.Scan;
import com.scamshield.scan.ScanRepository;
import com.scamshield.scan.Verdict;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    private final ScanRepository scanRepository;

    public DashboardService(ScanRepository scanRepository) {
        this.scanRepository = scanRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummary getSummaryForUser(UUID userId) {
        long total = scanRepository.countByUserId(userId);
        double avg = total == 0 ? 0.0 : Math.round(scanRepository.averageRiskScoreByUserId(userId) * 10.0) / 10.0;

        // Seed all 3 verdicts with 0 so charts stay consistent even with few scans.
        Map<Verdict, Long> verdictCounts = new EnumMap<>(Verdict.class);
        for (Verdict v : Verdict.values()) {
            verdictCounts.put(v, 0L);
        }
        for (Object[] row : scanRepository.countByVerdictForUser(userId)) {
            verdictCounts.put((Verdict) row[0], (Long) row[1]);
        }
        List<VerdictCount> byVerdict = verdictCounts.entrySet().stream()
                .map(e -> new VerdictCount(e.getKey().name(), e.getValue()))
                .toList();

        List<ScamTypeCount> byScamType = scanRepository.countByScamTypeForUser(userId).stream()
                .map(row -> new ScamTypeCount((String) row[0], (Long) row[1]))
                .toList();

        List<RecentScanSummary> recent = scanRepository.findTop5ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toSummary)
                .toList();

        return new DashboardSummary(total, avg, byVerdict, byScamType, recent);
    }

    private RecentScanSummary toSummary(Scan scan) {
        String text = scan.getMaskedText();
        String preview = text.length() <= 80 ? text : text.substring(0, 77) + "...";
        return new RecentScanSummary(
                scan.getId(),
                scan.getVerdict().name(),
                scan.getRiskScore(),
                scan.getScamType(),
                preview,
                scan.getCreatedAt()
        );
    }
}
