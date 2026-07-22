package com.apigateway.exception;

public class UnauthorizedException extends GatewayException {
    public UnauthorizedException(String message) {
        super(401, message);
    }

    public UnauthorizedException(String message, Throwable cause) {
        super(401, message, cause);
    }
}
