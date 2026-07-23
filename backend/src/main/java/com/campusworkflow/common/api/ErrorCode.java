package com.campusworkflow.common.api;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    SUCCESS("COMMON-0000", "Success", HttpStatus.OK),
    INVALID_REQUEST("COMMON-0400", "Invalid request", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED("COMMON-0401", "Authentication required", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("COMMON-0403", "Access denied", HttpStatus.FORBIDDEN),
    NOT_FOUND("COMMON-0404", "Resource not found", HttpStatus.NOT_FOUND),
    CONFLICT("COMMON-0409", "Request conflicts with current state", HttpStatus.CONFLICT),
    INTERNAL_ERROR("COMMON-0500", "Internal server error", HttpStatus.INTERNAL_SERVER_ERROR),
    INVALID_CREDENTIALS("IDENTITY-0401", "Invalid username or password", HttpStatus.UNAUTHORIZED),
    INVALID_TOKEN("IDENTITY-0402", "Invalid or expired token", HttpStatus.UNAUTHORIZED);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(String code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public String code() {
        return code;
    }

    public String message() {
        return message;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}
