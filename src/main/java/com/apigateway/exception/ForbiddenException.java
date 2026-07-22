package com.apigateway.exception;

public class ForbiddenException extends GatewayException {
    public ForbiddenException(String message) {
        super(403, message);
    }
}
