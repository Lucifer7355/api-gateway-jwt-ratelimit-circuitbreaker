package com.apigateway.auth;

import com.apigateway.config.GatewayProperties;
import com.apigateway.exception.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Objects;

@Service
public class JwtService {

    private final SecretKey key;
    private final String issuer;
    private final long ttlSeconds;
    private final Clock clock;

    public JwtService(GatewayProperties properties, Clock clock) {
        String secret = Objects.requireNonNull(properties.getJwt().getSecret(), "gateway.jwt.secret");
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 256 bits (32 bytes)");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = properties.getJwt().getIssuer();
        this.ttlSeconds = properties.getJwt().getAccessTokenTtlSeconds();
        this.clock = clock;
    }

    public String issueToken(String subject, List<String> roles) {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(roles, "roles");
        if (subject.isBlank()) {
            throw new IllegalArgumentException("subject must not be blank");
        }
        Instant now = clock.instant();
        Instant exp = now.plusSeconds(ttlSeconds);
        return Jwts.builder()
                .issuer(issuer)
                .subject(subject)
                .claim("roles", List.copyOf(roles))
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(key)
                .compact();
    }

    public AuthenticatedUser validateAndParse(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Missing bearer token");
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(issuer)
                    .clock(new io.jsonwebtoken.Clock() {
                        @Override
                        public Date now() {
                            return Date.from(clock.instant());
                        }
                    })
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String subject = claims.getSubject();
            if (subject == null || subject.isBlank()) {
                throw new UnauthorizedException("Token subject missing");
            }
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            if (roles == null) {
                roles = List.of();
            }
            return new AuthenticatedUser(subject, roles.stream().map(String::valueOf).toList());
        } catch (ExpiredJwtException e) {
            throw new UnauthorizedException("Token expired", e);
        } catch (JwtException | IllegalArgumentException e) {
            throw new UnauthorizedException("Invalid token", e);
        }
    }
}
