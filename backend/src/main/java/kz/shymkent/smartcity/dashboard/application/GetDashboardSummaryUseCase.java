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
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public GetDashboardSummaryUseCase(GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase,
                                      ComplaintRepository complaintRepository, TaskRepository taskRepository,
                                      org.springframework.jdbc.core.JdbcTemplate jdbc) {
        this.jdbc = jdbc;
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
        long rejected = departmentScope != null
                ? complaintRepository.countByDepartmentIdAndStatus(departmentScope, ComplaintStatus.REJECTED)
                : complaintRepository.countByStatus(ComplaintStatus.REJECTED);
        long openComplaints = Math.max(0, totalComplaints - resolvedComplaints - rejected);

        long totalTasks = departmentScope != null ? taskRepository.countByDepartmentId(departmentScope) : taskRepository.count();
        long closedTasks = departmentScope != null
                ? taskRepository.countByDepartmentIdAndStatus(departmentScope, TaskStatus.RESOLVED)
                + taskRepository.countByDepartmentIdAndStatus(departmentScope, TaskStatus.CLOSED)
                : taskRepository.countByStatus(TaskStatus.RESOLVED) + taskRepository.countByStatus(TaskStatus.CLOSED);
        long openTasks = Math.max(0, totalTasks - closedTasks);

        long overdue = jdbc.queryForObject("""
                SELECT count(*) FROM task.tasks WHERE status NOT IN ('RESOLVED','CLOSED') AND sla_due_at < now()
                  AND (CAST(? AS uuid) IS NULL OR department_id = CAST(? AS uuid))
                """, Long.class, departmentScope, departmentScope);
        Double onTime = jdbc.queryForObject("""
                SELECT 100.0 * avg(CASE WHEN h.resolved_at <= c.sla_due_at THEN 1 ELSE 0 END)
                FROM complaint.complaints c JOIN (SELECT complaint_id, min(changed_at) AS resolved_at
                    FROM complaint.status_history WHERE to_status = 'RESOLVED' GROUP BY complaint_id) h ON h.complaint_id = c.id
                WHERE c.sla_due_at IS NOT NULL AND (CAST(? AS uuid) IS NULL OR c.department_id = CAST(? AS uuid))
                """, Double.class, departmentScope, departmentScope);
        var rating = jdbc.queryForMap("""
                SELECT avg(rating)::float8 AS average, count(rating) AS total FROM complaint.complaints
                WHERE CAST(? AS uuid) IS NULL OR department_id = CAST(? AS uuid)
                """, departmentScope, departmentScope);

        return new DashboardSummary(totalComplaints, openComplaints, resolvedComplaints, totalTasks, openTasks, rejected, overdue, onTime, (Double) rating.get("average"), (Long) rating.get("total"),
                stats.byStatus(), stats.byCategory(), stats.byDistrict(), stats.byMonth(), stats.resolutionByDepartment());
    }
}
