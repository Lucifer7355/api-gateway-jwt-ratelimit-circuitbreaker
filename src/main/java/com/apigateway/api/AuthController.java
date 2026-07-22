package com.apigateway.api;

import com.apigateway.api.dto.LoginRequest;
import com.apigateway.api.dto.TokenResponse;
import com.apigateway.auth.DemoUserStore;
import com.apigateway.auth.JwtService;
import com.apigateway.config.GatewayProperties;
import com.apigateway.exception.UnauthorizedException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final DemoUserStore userStore;
    private final JwtService jwtService;
    private final GatewayProperties properties;

    public AuthController(DemoUserStore userStore, JwtService jwtService, GatewayProperties properties) {
        this.userStore = userStore;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        var user = userStore.authenticate(request.username(), request.password())
                .orElseThrow(() -> new UnauthorizedException("Invalid username or password"));
        String token = jwtService.issueToken(user.username(), user.roles());
        return ResponseEntity.ok(new TokenResponse(
                token,
                "Bearer",
                properties.getJwt().getAccessTokenTtlSeconds(),
                user.username(),
                user.roles()
        ));
    }
}
