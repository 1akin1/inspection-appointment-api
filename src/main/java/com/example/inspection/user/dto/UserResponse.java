package com.example.inspection.user.dto;

import com.example.inspection.user.Role;
import com.example.inspection.user.User;

public record UserResponse(Long id, String email, String fullName, Role role, Long stationId,
        boolean active) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
                user.getStation() == null ? null : user.getStation().getId(), user.isActive());
    }
}
