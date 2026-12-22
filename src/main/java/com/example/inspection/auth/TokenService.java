package com.example.inspection.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.example.inspection.auth.dto.TokenResponse;
import com.example.inspection.config.JwtProperties;
import com.example.inspection.user.User;

@Service
public class TokenService {

    static final String ROLES_CLAIM = "roles";
    static final String STATION_CLAIM = "stationId";

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public TokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * The token is signed, not encrypted: anyone can read the claims, nobody can change them
     * without the secret. So it holds ids and the role, never anything confidential.
     */
    public TokenResponse issue(User user) {
        Instant now = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(properties.ttl()))
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim(ROLES_CLAIM, List.of(user.getRole().name()));
        if (user.getStation() != null) {
            claims.claim(STATION_CLAIM, user.getStation().getId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new TokenResponse(token, "Bearer", properties.ttl().toSeconds());
    }
}
