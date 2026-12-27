package com.teaworks.model;

import java.util.List;
import java.util.Optional;

public record PluckerWeekData(
        Plucker plucker,
        String groupCode,
        List<DailyPluckSummary> dailySummaries,
        List<PendingAdjustment> pendingAdjustments,
        Optional<Advance> activeAdvance
) {
}
