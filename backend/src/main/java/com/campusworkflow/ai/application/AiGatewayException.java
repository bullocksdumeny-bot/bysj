package com.campusworkflow.ai.application;

public class AiGatewayException extends RuntimeException {
    public enum Code { DISABLED, NOT_CONFIGURED, AUTHENTICATION_FAILED, INSUFFICIENT_BALANCE, INVALID_REQUEST, RATE_LIMITED, PROVIDER_UNAVAILABLE, TIMEOUT, INVALID_RESPONSE, OUTPUT_VALIDATION_FAILED }
    private final Code code;
    public AiGatewayException(Code code,String message){super(message);this.code=code;}
    public Code code(){return code;}
}
