package com.apigateway.exception;

public class RouteNotFoundException extends GatewayException {
    public RouteNotFoundException(String message) {
        super(404, message);
    }
}
