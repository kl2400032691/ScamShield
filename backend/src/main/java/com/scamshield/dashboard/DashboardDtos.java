package com.scamshield.dashboard;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DashboardDtos {

    private DashboardDtos() {}

    public record VerdictCount(String verdict, long count) {}

    public record ScamTypeCount(String scamType, long count) {}

    public record RecentScanSummary(
            UUID id,
            String verdict,
            int riskScore,
            String scamType,
            String previewText,
            Instant createdAt
    ) {}

    public record DashboardSummary(
            long totalScans,
            double averageRiskScore,
            List<VerdictCount> byVerdict,
            List<ScamTypeCount> byScamType,
            List<RecentScanSummary> recentScans
    ) {}
}
