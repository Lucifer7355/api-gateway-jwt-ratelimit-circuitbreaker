package com.apigateway.routing;

import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Resolves relative upstream paths (e.g. /upstream/orders) against the live server port.
 * Critical for tests with RANDOM_PORT and for single-JVM demos.
 */
@Component
public class UpstreamUrlResolver {

    private volatile int port = 8080;

    @EventListener
    public void onWebServerReady(WebServerInitializedEvent event) {
        this.port = event.getWebServer().getPort();
    }

    public String resolve(String upstream) {
        if (upstream == null || upstream.isBlank()) {
            throw new IllegalArgumentException("upstream must not be blank");
        }
        if (upstream.startsWith("/")) {
            return "http://127.0.0.1:" + port + upstream;
        }
        return upstream
                .replace("localhost:8080", "127.0.0.1:" + port)
                .replace("127.0.0.1:8080", "127.0.0.1:" + port);
    }

    public int port() {
        return port;
    }
}
