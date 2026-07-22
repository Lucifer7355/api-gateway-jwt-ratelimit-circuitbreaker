package com.apigateway.auth;

import com.apigateway.config.GatewayProperties;
import com.apigateway.exception.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private AtomicLong millis;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        millis = new AtomicLong(Instant.parse("2026-01-01T00:00:00Z").toEpochMilli());
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochMilli(millis.get());
            }
        };
        GatewayProperties props = new GatewayProperties();
        props.getJwt().setSecret("change-me-to-a-very-long-secret-key-at-least-256-bits-for-hs256!!");
        props.getJwt().setIssuer("api-gateway");
        props.getJwt().setAccessTokenTtlSeconds(60);
        jwtService = new JwtService(props, clock);
    }

    @Test
    void issueToken_thenValidate_returnsClaims() {
        String token = jwtService.issueToken("alice", List.of("USER", "ADMIN"));
        AuthenticatedUser user = jwtService.validateAndParse(token);
        assertEquals("alice", user.subject());
        assertTrue(user.roles().contains("USER"));
        assertTrue(user.hasAnyRole(List.of("ADMIN")));
    }

    @Test
    void validateAndParse_whenExpired_throwsUnauthorized() {
        String token = jwtService.issueToken("alice", List.of("USER"));
        millis.addAndGet(61_000);
        assertThrows(UnauthorizedException.class, () -> jwtService.validateAndParse(token));
    }

    @Test
    void validateAndParse_whenTampered_throwsUnauthorized() {
        String token = jwtService.issueToken("alice", List.of("USER"));
        assertThrows(UnauthorizedException.class, () -> jwtService.validateAndParse(token + "tamper"));
    }
}
