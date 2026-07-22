package com.apigateway.filter;

import com.apigateway.auth.AuthenticatedUser;
import com.apigateway.auth.JwtService;
import com.apigateway.exception.ForbiddenException;
import com.apigateway.exception.UnauthorizedException;
import com.apigateway.routing.RouteDefinition;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(30)
public class AuthenticationFilter implements GatewayFilter {

    private final JwtService jwtService;

    public AuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void filter(GatewayContext context, GatewayFilterChain chain) throws Exception {
        RouteDefinition route = context.route();
        if (!route.authRequired()) {
            chain.doFilter(context);
            return;
        }

        String header = context.request().getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Authorization Bearer token required");
        }
        String token = header.substring("Bearer ".length()).trim();
        AuthenticatedUser user = jwtService.validateAndParse(token);
        if (!user.hasAnyRole(route.requiredRoles())) {
            throw new ForbiddenException("Insufficient role for route '" + route.id() + "'");
        }
        context.setUser(user);
        context.response().setHeader("X-User-Id", user.subject());
        chain.doFilter(context);
    }
}
