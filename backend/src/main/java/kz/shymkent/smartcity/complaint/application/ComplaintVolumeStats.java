package kz.shymkent.smartcity.complaint.application;

import java.util.List;

/** Aggregate read model produced by {@link GetComplaintVolumeStatsUseCase} -- the single
 *  source both {@code dashboard.presentation.DashboardController} (mini-project #3) and
 *  {@code ai.presentation.ForecastController} (mini-project #10) build on, so the two
 *  screens can never silently disagree about how a metric is computed. */
public record ComplaintVolumeStats(
        List<StatusCount> byStatus,
        List<CategoryCount> byCategory,
        List<DistrictCount> byDistrict,
        List<MonthlyCategoryCount> byMonth,
        List<DepartmentResolutionStat> resolutionByDepartment
) {
    public record StatusCount(String status, long count) {
    }

    public record CategoryCount(String categoryId, long count) {
    }

    public record DistrictCount(String districtId, long count) {
    }

    /** {@code yearMonth} is "YYYY-MM" (e.g. "2026-03"), pre-formatted in SQL -- see
     *  {@code ComplaintRepository.countByMonthAndCategoryRaw}. */
    public record MonthlyCategoryCount(String yearMonth, String categoryId, long count) {
    }

    public record DepartmentResolutionStat(String departmentId, double avgResolutionHours, long resolvedCount) {
    }
}
