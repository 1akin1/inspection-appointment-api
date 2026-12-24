package com.example.inspection.user;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.inspection.auth.AuthService;
import com.example.inspection.common.BusinessRuleException;
import com.example.inspection.common.ConflictException;
import com.example.inspection.common.NotFoundException;
import com.example.inspection.station.Station;
import com.example.inspection.station.StationService;
import com.example.inspection.user.dto.CreateUserRequest;
import com.example.inspection.user.dto.UpdateUserRequest;
import com.example.inspection.user.dto.UserResponse;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final StationService stationService;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, StationService stationService,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.stationService = stationService;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse get(Long id) {
        return UserResponse.from(findOrThrow(id));
    }

    @Transactional
    public UserResponse createByAdmin(CreateUserRequest request) {
        requireStaffOrAdmin(request.role(), request.stationId());
        String email = AuthService.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        Station station = findStation(request.stationId());
        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName().trim(),
                request.role(), station);
        return UserResponse.from(userRepository.save(user));
    }

    /** Owners are left out: an admin manages the staff and has no reason to browse customers. */
    public List<UserResponse> listStaffAndAdmins() {
        return userRepository.findByRoleInOrderByFullName(List.of(Role.STAFF, Role.ADMIN)).stream()
                .map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse updateByAdmin(Long adminId, Long userId, UpdateUserRequest request) {
        User user = findStaffOrAdmin(userId);
        requireStaffOrAdmin(request.role(), request.stationId());
        // Nobody can lock themselves out, so there is always at least one working admin.
        if (userId.equals(adminId) && (request.role() != Role.ADMIN || !request.active())) {
            throw new BusinessRuleException("You cannot deactivate or demote your own account");
        }
        user.update(request.fullName().trim(), request.role(), findStation(request.stationId()), request.active());
        if (request.password() != null) {
            user.changePassword(passwordEncoder.encode(request.password()));
        }
        return UserResponse.from(user);
    }

    @Transactional
    public void deleteByAdmin(Long adminId, Long userId) {
        if (userId.equals(adminId)) {
            throw new BusinessRuleException("You cannot delete your own account");
        }
        userRepository.delete(findStaffOrAdmin(userId));
        try {
            userRepository.flush(); // now, so that the foreign keys answer here and not at commit
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("This person has recorded inspections or measurements; deactivate the account instead");
        }
    }

    private User findStaffOrAdmin(Long id) {
        return userRepository.findById(id).filter(u -> u.getRole() != Role.OWNER)
                .orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }

    private static void requireStaffOrAdmin(Role role, Long stationId) {
        if (role == Role.OWNER) {
            throw new BusinessRuleException("Owners sign up themselves via /auth/register");
        }
        if (role == Role.STAFF && stationId == null) {
            throw new BusinessRuleException("A staff account needs a stationId");
        }
    }

    private Station findStation(Long stationId) {
        return stationId == null ? null : stationService.findOrThrow(stationId);
    }

    public User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }
}
