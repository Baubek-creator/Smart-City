package kz.shymkent.smartcity.dashboard.application;

import kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats;
import kz.shymkent.smartcity.complaint.application.GetComplaintVolumeStatsUseCase;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.task.domain.TaskStatus;
import kz.shymkent.smartcity.task.infrastructure.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GetDashboardSummaryUseCase {

    private final GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase;
    private final ComplaintRepository complaintRepository;
    private final TaskRepository taskRepository;

    public GetDashboardSummaryUseCase(GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase,
                                      ComplaintRepository complaintRepository, TaskRepository taskRepository) {
        this.getComplaintVolumeStatsUseCase = getComplaintVolumeStatsUseCase;
        this.complaintRepository = complaintRepository;
        this.taskRepository = taskRepository;
    }

    /** @param departmentScope null for citywide roles (CITY_EXECUTIVE, SYSTEM_ADMINISTRATOR). */
    public DashboardSummary get(UUID departmentScope) {
        ComplaintVolumeStats stats = getComplaintVolumeStatsUseCase.get(departmentScope);

        long totalComplaints = departmentScope != null
                ? complaintRepository.countByDepartmentId(departmentScope)
                : complaintRepository.count();
        long resolvedComplaints = departmentScope != null
                ? complaintRepository.countByDepartmentIdAndStatus(departmentScope, ComplaintStatus.RESOLVED)
                + complaintRepository.countByDepartmentIdAndStatus(departmentScope, ComplaintStatus.CLOSED)
                : complaintRepository.countByStatus(ComplaintStatus.RESOLVED) + complaintRepository.countByStatus(ComplaintStatus.CLOSED);
        long openComplaints = Math.max(0, totalComplaints - resolvedComplaints);

        long totalTasks = departmentScope != null ? taskRepository.countByDepartmentId(departmentScope) : taskRepository.count();
        long closedTasks = departmentScope != null
                ? taskRepository.countByDepartmentIdAndStatus(departmentScope, TaskStatus.RESOLVED)
                + taskRepository.countByDepartmentIdAndStatus(departmentScope, TaskStatus.CLOSED)
                : taskRepository.countByStatus(TaskStatus.RESOLVED) + taskRepository.countByStatus(TaskStatus.CLOSED);
        long openTasks = Math.max(0, totalTasks - closedTasks);

        return new DashboardSummary(totalComplaints, openComplaints, resolvedComplaints, totalTasks, openTasks,
                stats.byStatus(), stats.byCategory(), stats.byDistrict(), stats.byMonth(), stats.resolutionByDepartment());
    }
}
