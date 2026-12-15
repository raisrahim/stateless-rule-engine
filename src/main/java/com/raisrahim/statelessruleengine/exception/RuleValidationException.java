package com.raisrahim.statelessruleengine.exception;

import org.springframework.http.HttpStatus;

public class RuleValidationException extends ApiException {
    public RuleValidationException(String message) {
        super("RULE_VALIDATION_FAILED", HttpStatus.BAD_REQUEST, message);
    }
}
