package com.apigateway.exception;

public class RateLimitExceededException extends GatewayException {

    private final long limit;
    private final long resetEpochSeconds;

    public RateLimitExceededException(long limit, long resetEpochSeconds) {
        super(429, "Rate limit exceeded");
        this.limit = limit;
        this.resetEpochSeconds = resetEpochSeconds;
    }

    public long limit() {
        return limit;
    }

    public long resetEpochSeconds() {
        return resetEpochSeconds;
    }
}
