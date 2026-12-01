package kz.shymkent.smartcity.user.application;

import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.domain.UserType;
import kz.shymkent.smartcity.user.infrastructure.CitizenRepository;
import kz.shymkent.smartcity.user.infrastructure.StaffProfileRepository;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class GetCurrentUserProfileUseCase {

    private final UserRepository userRepository;
    private final CitizenRepository citizenRepository;
    private final StaffProfileRepository staffProfileRepository;

    public GetCurrentUserProfileUseCase(UserRepository userRepository, CitizenRepository citizenRepository,
                                         StaffProfileRepository staffProfileRepository) {
        this.userRepository = userRepository;
        this.citizenRepository = citizenRepository;
        this.staffProfileRepository = staffProfileRepository;
    }

    @Transactional(readOnly = true)
    public UserProfile get(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String fullName;
        UUID departmentId = null;
        if (user.getUserType() == UserType.STAFF) {
            var staff = staffProfileRepository.findById(userId).orElse(null);
            fullName = staff != null ? staff.getFullName() : null;
            departmentId = staff != null ? staff.getDepartmentId() : null;
        } else {
            var citizen = citizenRepository.findById(userId).orElse(null);
            fullName = citizen != null ? citizen.getFullName() : null;
        }

        return new UserProfile(user.getId(), user.getEmail(), fullName, user.getRole(),
                user.getUserType().name(), departmentId, user.getPreferredLanguage(), user.isMfaEnabled());
    }
}
