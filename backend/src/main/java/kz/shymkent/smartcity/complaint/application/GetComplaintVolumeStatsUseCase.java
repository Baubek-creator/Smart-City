package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Backs the Dashboard (mini-project #3) and, via {@code ai.application.
 *  ForecastComplaintVolumeUseCase}, the AI Forecast (mini-project #10). Kept in
 *  {@code complaint.application} -- not {@code dashboard} or {@code ai} -- because
 *  complaint data belongs to the complaint module; everyone else reads it through here. */
@Service
@Transactional(readOnly = true)
public class GetComplaintVolumeStatsUseCase {

    private final ComplaintRepository complaintRepository;

    public GetComplaintVolumeStatsUseCase(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    /** Citywide, unscoped -- used by the AI Forecast (mini-project #10) and the Open Data
     *  catalog (mini-project #9), both of which are intentionally citywide regardless of
     *  who's asking. Dashboard callers should use {@link #get(UUID)} instead. */
    public ComplaintVolumeStats get() {
        return get(null);
    }

    /** @param departmentScope null for citywide roles (CITY_EXECUTIVE, SYSTEM_ADMINISTRATOR);
     *                         a department id restricts every breakdown to that department so
     *                         DEPARTMENT_HEAD/DEPARTMENT_STAFF dashboards don't show other
     *                         departments' charts. */
    public ComplaintVolumeStats get(UUID departmentScope) {
        List<Object[]> statusRows = departmentScope != null
                ? complaintRepository.countByStatusRawForDepartment(departmentScope) : complaintRepository.countByStatusRaw();
        List<ComplaintVolumeStats.StatusCount> byStatus = statusRows.stream()
                .map(r -> new ComplaintVolumeStats.StatusCount((String) r[0], (Long) r[1]))
                .toList();

        List<Object[]> categoryRows = departmentScope != null
                ? complaintRepository.countByCategoryRawForDepartment(departmentScope) : complaintRepository.countByCategoryRaw();
        List<ComplaintVolumeStats.CategoryCount> byCategory = categoryRows.stream()
                .map(r -> new ComplaintVolumeStats.CategoryCount((String) r[0], (Long) r[1]))
                .toList();

        List<Object[]> districtRows = departmentScope != null
                ? complaintRepository.countByDistrictRawForDepartment(departmentScope) : complaintRepository.countByDistrictRaw();
        List<ComplaintVolumeStats.DistrictCount> byDistrict = districtRows.stream()
                .map(r -> new ComplaintVolumeStats.DistrictCount((String) r[0], (Long) r[1]))
                .toList();

        List<Object[]> monthRows = departmentScope != null
                ? complaintRepository.countByMonthAndCategoryRawForDepartment(departmentScope)
                : complaintRepository.countByMonthAndCategoryRaw();
        List<ComplaintVolumeStats.MonthlyCategoryCount> byMonth = monthRows.stream()
                .map(r -> new ComplaintVolumeStats.MonthlyCategoryCount((String) r[0], (String) r[1], (Long) r[2]))
                .toList();

        List<Object[]> resolutionRows = departmentScope != null
                ? complaintRepository.avgResolutionHoursForDepartment(departmentScope)
                : complaintRepository.avgResolutionHoursByDepartmentRaw();
        List<ComplaintVolumeStats.DepartmentResolutionStat> resolution = resolutionRows.stream()
                .map(r -> new ComplaintVolumeStats.DepartmentResolutionStat((String) r[0],
                        r[1] == null ? 0.0 : ((Number) r[1]).doubleValue(), (Long) r[2]))
                .toList();

        return new ComplaintVolumeStats(byStatus, byCategory, byDistrict, byMonth, resolution);
    }
}
