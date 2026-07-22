package com.apigateway.routing;

import com.apigateway.exception.RouteNotFoundException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Longest-prefix match route registry.
 */
public final class RouteRegistry {

    private final Map<String, RouteDefinition> byId = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<RouteDefinition> ordered = new CopyOnWriteArrayList<>();

    public void register(RouteDefinition route) {
        Objects.requireNonNull(route, "route");
        byId.put(route.id(), route);
        rebuild();
    }

    public Optional<RouteDefinition> findById(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public RouteDefinition requireMatch(String path) {
        return match(path).orElseThrow(() -> new RouteNotFoundException("No route for path: " + path));
    }

    public Optional<RouteDefinition> match(String path) {
        for (RouteDefinition route : ordered) {
            if (route.matches(path)) {
                return Optional.of(route);
            }
        }
        return Optional.empty();
    }

    public Collection<RouteDefinition> all() {
        return List.copyOf(ordered);
    }

    private void rebuild() {
        List<RouteDefinition> sorted = new ArrayList<>(byId.values());
        sorted.sort(Comparator.comparingInt((RouteDefinition r) -> r.pathPrefix().length()).reversed());
        ordered.clear();
        ordered.addAll(sorted);
    }
}
