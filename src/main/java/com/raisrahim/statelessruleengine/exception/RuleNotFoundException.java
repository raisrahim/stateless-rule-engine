package com.raisrahim.statelessruleengine.exception;

import org.springframework.http.HttpStatus;

public class RuleNotFoundException extends ApiException {
    public RuleNotFoundException(String message) {
        super("RULE_NOT_FOUND", HttpStatus.NOT_FOUND, message);
    }
}
