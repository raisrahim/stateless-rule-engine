package com.raisrahim.statelessruleengine.exception;

import org.springframework.http.HttpStatus;

public class InvalidDateTimeFormatException extends ApiException {
    public InvalidDateTimeFormatException(String message) {
        super("INVALID_DATETIME_FORMAT", HttpStatus.BAD_REQUEST, message);
    }
}
