package com.example.inspection.user.dto;

import com.example.inspection.user.Role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The email is the login name and stays. A password is optional: null keeps the current one. */
public record UpdateUserRequest(
        @NotBlank @Size(max = 120) String fullName,
        @NotNull Role role,
        Long stationId,
        @NotNull Boolean active,
        @Size(min = 8, max = 72) String password) {
}
