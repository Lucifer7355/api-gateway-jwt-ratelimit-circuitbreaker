package com.apigateway.auth;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Demo credential store. Replace with IdP / user DB in production.
 */
public final class DemoUserStore {

    private final Map<String, DemoUser> users = new ConcurrentHashMap<>();

    public DemoUserStore() {
        users.put("alice", new DemoUser("alice", "alice-secret", java.util.List.of("USER")));
        users.put("bob", new DemoUser("bob", "bob-secret", java.util.List.of("USER", "ADMIN")));
        users.put("carol", new DemoUser("carol", "carol-secret", java.util.List.of("USER")));
    }

    public Optional<DemoUser> authenticate(String username, String password) {
        DemoUser user = users.get(username);
        if (user == null || !user.password().equals(password)) {
            return Optional.empty();
        }
        return Optional.of(user);
    }

    public record DemoUser(String username, String password, java.util.List<String> roles) {
    }
}
