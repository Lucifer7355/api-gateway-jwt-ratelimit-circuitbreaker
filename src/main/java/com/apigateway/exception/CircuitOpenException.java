package com.apigateway.exception;

public class CircuitOpenException extends GatewayException {

    private final String routeId;

    public CircuitOpenException(String routeId, String message) {
        super(503, message);
        this.routeId = routeId;
    }

    public String routeId() {
        return routeId;
    }
}
