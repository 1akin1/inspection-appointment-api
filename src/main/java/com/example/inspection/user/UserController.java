package com.example.inspection.user;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.inspection.auth.AuthUser;
import com.example.inspection.user.dto.CreateUserRequest;
import com.example.inspection.user.dto.UpdateUserRequest;
import com.example.inspection.user.dto.UserResponse;

import jakarta.validation.Valid;

@RestController
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return userService.get(AuthUser.from(jwt).id());
    }

    /** Protected by the "/admin/**" rule in SecurityConfig. */
    @PostMapping("/admin/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        return userService.createByAdmin(request);
    }

    @GetMapping("/admin/users")
    public List<UserResponse> listUsers() {
        return userService.listStaffAndAdmins();
    }

    @PutMapping("/admin/users/{id}")
    public UserResponse updateUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request) {
        return userService.updateByAdmin(AuthUser.from(jwt).id(), id, request);
    }

    @DeleteMapping("/admin/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        userService.deleteByAdmin(AuthUser.from(jwt).id(), id);
    }
}
