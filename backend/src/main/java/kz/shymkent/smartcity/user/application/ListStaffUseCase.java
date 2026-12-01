package kz.shymkent.smartcity.user.application;

import kz.shymkent.smartcity.user.domain.StaffProfile;
import kz.shymkent.smartcity.user.infrastructure.StaffProfileRepository;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** See {@link StaffDirectoryEntry}. Department-scoped only -- there is deliberately no
 *  "list every staff account citywide" mode in this pass, to keep the payload small and
 *  because every caller (task assignment, appointment slot ownership) only ever needs
 *  "who works in this department". */
@Service
public class ListStaffUseCase {

    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;

    public ListStaffUseCase(StaffProfileRepository staffProfileRepository, UserRepository userRepository) {
        this.staffProfileRepository = staffProfileRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<StaffDirectoryEntry> byDepartment(UUID departmentId) {
        List<StaffProfile> profiles = staffProfileRepository.findByDepartmentId(departmentId);
        return profiles.stream()
                .map(p -> userRepository.findById(p.getUserId())
                        .map(u -> new StaffDirectoryEntry(u.getId(), p.getFullName(), u.getEmail(), u.getRole(), p.getDepartmentId()))
                        .orElse(null))
                .filter(java.util.Objects::nonNull)
                .sorted((a, b) -> a.fullName().compareToIgnoreCase(b.fullName()))
                .toList();
    }
}
