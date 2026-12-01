package kz.shymkent.smartcity.dashboard.application;

import kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats;

import java.util.List;

/**
 * Mini-project #3. Headline scalar counts ({@code totalComplaints}, {@code openTasks},
 * etc.) are department-scoped when the caller is department staff/head, per BR-DASH --
 * see {@code GetDashboardSummaryUseCase}. The breakdown lists are always citywide
 * context (by design, to keep this pass's aggregate SQL in one place --
 * {@code complaint.infrastructure.ComplaintRepository}'s native queries -- rather than
 * parameterizing every breakdown by department too); that trade-off is deliberate and
 * documented here rather than silently assumed.
 */
public record DashboardSummary(
        long totalComplaints,
        long openComplaints,
        long resolvedComplaints,
        long totalTasks,
        long openTasks,
        long rejectedComplaints,
        long overdueTasks,
        Double onTimePercent,
        Double averageRating,
        long ratedComplaints,
        List<ComplaintVolumeStats.StatusCount> complaintsByStatus,
        List<ComplaintVolumeStats.CategoryCount> complaintsByCategory,
        List<ComplaintVolumeStats.DistrictCount> complaintsByDistrict,
        List<ComplaintVolumeStats.MonthlyCategoryCount> complaintsByMonth,
        List<ComplaintVolumeStats.DepartmentResolutionStat> resolutionByDepartment
) {
}
