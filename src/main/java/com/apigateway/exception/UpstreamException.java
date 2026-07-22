package com.apigateway.exception;

public class UpstreamException extends GatewayException {
    public UpstreamException(String message, Throwable cause) {
        super(502, message, cause);
    }
}
