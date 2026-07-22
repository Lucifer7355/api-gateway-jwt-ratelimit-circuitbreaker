package com.apigateway.auth;

import java.util.List;
import java.util.Objects;

/**
 * Immutable principal extracted from a validated JWT.
 */
public final class AuthenticatedUser {

    private final String subject;
    private final List<String> roles;

    public AuthenticatedUser(String subject, List<String> roles) {
        this.subject = Objects.requireNonNull(subject, "subject");
        this.roles = List.copyOf(Objects.requireNonNull(roles, "roles"));
    }

    public String subject() {
        return subject;
    }

    public List<String> roles() {
        return roles;
    }

    public boolean hasAnyRole(List<String> required) {
        if (required == null || required.isEmpty()) {
            return true;
        }
        for (String role : required) {
            if (roles.contains(role)) {
                return true;
            }
        }
        return false;
    }
}
