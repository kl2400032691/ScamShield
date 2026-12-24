package com.scamshield.common;

import org.springframework.http.HttpStatus;

/**
 * Clean domain exception mapped directly to an HTTP status code.
 */
public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
