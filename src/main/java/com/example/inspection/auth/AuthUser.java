package com.example.inspection.auth;

import org.springframework.security.oauth2.jwt.Jwt;

import com.example.inspection.user.Role;

/** The caller, as read from a validated JWT. Lets services avoid a DB lookup per request. */
public record AuthUser(Long id, Role role, Long stationId) {

    public static AuthUser from(Jwt jwt) {
        Number station = jwt.getClaim(TokenService.STATION_CLAIM);
        return new AuthUser(Long.valueOf(jwt.getSubject()),
                Role.valueOf(jwt.getClaimAsStringList(TokenService.ROLES_CLAIM).getFirst()),
                station == null ? null : station.longValue());
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
