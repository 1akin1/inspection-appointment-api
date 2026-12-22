package com.example.inspection.user;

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
        if (request.role() == Role.OWNER) {
            throw new BusinessRuleException("Owners sign up themselves via /auth/register");
        }
        if (request.role() == Role.STAFF && request.stationId() == null) {
            throw new BusinessRuleException("A staff account needs a stationId");
        }
        String email = AuthService.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        Station station = request.stationId() == null ? null : stationService.findOrThrow(request.stationId());
        User user = new User(email, passwordEncoder.encode(request.password()), request.fullName().trim(),
                request.role(), station);
        return UserResponse.from(userRepository.save(user));
    }

    public User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }
}
