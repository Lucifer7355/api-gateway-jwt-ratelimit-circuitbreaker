package com.apigateway.circuitbreaker;

/**
 * Classic circuit breaker states (Netflix Hystrix / Resilience4j model).
 */
public enum CircuitState {
    CLOSED,
    OPEN,
    HALF_OPEN
}
